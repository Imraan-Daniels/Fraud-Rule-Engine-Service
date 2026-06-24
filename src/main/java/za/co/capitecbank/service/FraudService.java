package za.co.capitecbank.service;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import za.co.capitecbank.dto.request.SubmitTransactionRequest;
import za.co.capitecbank.dto.request.UpdateCategoryRuleRequest;
import za.co.capitecbank.dto.response.CategoryRuleResponse;
import za.co.capitecbank.dto.response.FraudAssessmentResponse;
import za.co.capitecbank.dto.response.SubmitTransactionResponse;
import za.co.capitecbank.entity.*;
import za.co.capitecbank.exception.BusinessException;
import za.co.capitecbank.repository.*;
import za.co.capitecbank.scoring.CategoryRuleSet;
import za.co.capitecbank.scoring.ScoringEngine;
import za.co.capitecbank.scoring.ScoringEngine.ScoringContext;
import za.co.capitecbank.scoring.ScoringEngine.ScoringResult;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Orchestrates the full fraud scoring flow for the new category-based model.
 * Operates entirely independently of FraudEvaluationService (the legacy system).
 *
 * Flow per transaction:
 *  1. Validate customer + product exist
 *  2. Load category rules from DB
 *  3. Query frequency and velocity counts
 *  4. Evaluate user profile deviation (5th rule)
 *  5. Run ScoringEngine with CategoryRuleSet + context
 *  6. Persist Transaction, FraudResult, AuditLog
 *  7. Update user profile
 *  8. Return full FraudAssessmentResponse
 */
@Service
@RequiredArgsConstructor
public class FraudService {

    private static final Logger log = LoggerFactory.getLogger(FraudService.class);

    private final CustomerRepository      customerRepository;
    private final ProductRepository       productRepository;
    private final CategoryRuleRepository  categoryRuleRepository;
    private final TransactionRepository   transactionRepository;
    private final FraudResultRepository   fraudResultRepository;
    private final AuditLogRepository      auditLogRepository;
    private final UserProfileService      userProfileService;
    private final ScoringEngine           scoringEngine;

    // -------------------------------------------------------------------------
    // POST /api/transactions
    // -------------------------------------------------------------------------

    @Transactional
    public SubmitTransactionResponse submitTransaction(SubmitTransactionRequest request) {
        log.info("Received transaction: customerId={} productId={} amount={}",
                request.customerId(), request.productId(), request.amount());

        // 1. Load and validate customer
        Customer customer = customerRepository.findById(request.customerId())
                .orElseThrow(() -> new BusinessException(
                        "Customer not found: " + request.customerId(), HttpStatus.NOT_FOUND));

        // 2. Load and validate product (eager-fetches category via join)
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new BusinessException(
                        "Product not found: " + request.productId(), HttpStatus.NOT_FOUND));

        Category category = product.getCategory();

        // 3. Load category rules from DB (never hardcoded)
        CategoryRule ruleEntity = categoryRuleRepository
                .findByCategory_CategoryId(category.getCategoryId())
                .orElseThrow(() -> new BusinessException(
                        "No rules configured for category: " + category.getCategoryCode(),
                        HttpStatus.UNPROCESSABLE_ENTITY));

        CategoryRuleSet ruleSet = CategoryRuleSet.from(ruleEntity);

        ZonedDateTime txZdt = request.transactionTime().atZone(ZoneOffset.UTC);

        // 4. Persist the transaction so counts below include it
        Transaction transaction = transactionRepository.save(Transaction.builder()
                .customer(customer)
                .product(product)
                .amount(request.amount())
                .transactionTime(request.transactionTime())
                .build());

        // 5. Frequency count: same customer, same category, today (UTC)
        Instant dayStart = txZdt.truncatedTo(ChronoUnit.DAYS).toInstant();
        Instant dayEnd   = dayStart.plus(1, ChronoUnit.DAYS);
        long freqCount = transactionRepository.countByCustomerAndCategoryToday(
                customer.getCustomerId(), category.getCategoryId(), dayStart, dayEnd);

        // 6. Velocity count: same customer, same product, within rolling window
        Instant windowStart = request.transactionTime()
                .minus(ruleSet.velocityWindowMinutes(), ChronoUnit.MINUTES);
        long velocityCount = transactionRepository.countByCustomerAndProductSince(
                customer.getCustomerId(), product.getProductId(), windowStart);

        // 7. User profile evaluations (deviation rules + whitelist) — scoped to this category
        UserProfile profile = userProfileService.getOrCreateProfile(customer, category);

        // Amount deviation — is this amount unusually high for this customer?
        int profilePoints  = userProfileService.evaluateProfileDeviation(profile, request.amount());
        boolean profileFired = profilePoints > 0;

        // Frequency deviation — is today's count unusually high for this customer?
        int freqDeviationPoints  = userProfileService.evaluateFrequencyDeviation(profile, freqCount);
        boolean freqDeviationFired = freqDeviationPoints > 0;

        // Whitelist — is this behaviour provably normal for this customer?
        int txHour = txZdt.getHour();
        boolean amountWithinNormal    = userProfileService.isAmountWithinNormal(profile, request.amount());
        boolean frequencyWithinNormal = userProfileService.isFrequencyWithinNormal(profile, freqCount);
        boolean timeWithinNormal      = userProfileService.isTimeWithinNormal(profile, txHour);

        // 8. Run scoring engine (category-agnostic)
        ScoringContext ctx = new ScoringContext(
                request.amount(),
                txZdt,
                freqCount,
                velocityCount,
                profileFired,
                profilePoints,
                freqDeviationFired,
                freqDeviationPoints,
                amountWithinNormal,
                frequencyWithinNormal,
                timeWithinNormal
        );
        ScoringResult result = scoringEngine.evaluate(ruleSet, ctx);

        log.info("Scoring result: transactionId={} score={} riskLevel={} decision={}",
                transaction.getTransactionId(), result.totalScore(), result.riskLevel(), result.decision());

        // 9. Persist FraudResult
        FraudResult fraudResult = fraudResultRepository.save(FraudResult.builder()
                .transaction(transaction)
                .totalScore(result.totalScore())
                .riskLevel(result.riskLevel())
                .decision(result.decision())
                .amountFired(result.amountFired())
                .freqFired(result.freqFired())
                .velocityFired(result.velocityFired())
                .timeFired(result.timeFired())
                .profileFired(result.profileFired())
                .whitelistedRules(result.whitelistedRules())
                .build());

        // 10. Persist AuditLog (always, regardless of outcome)
        auditLogRepository.save(AuditLog.builder()
                .transaction(transaction)
                .fraudResult(fraudResult)
                .actionTaken(result.decision())
                // Notification would be triggered here for HIGH-risk; marked true for BLOCK
                .notificationSent(result.decision() == za.co.capitecbank.enums.Decision.BLOCK)
                .build());

        // 11. Update user profile (always, win or lose)
        userProfileService.updateProfile(profile, transaction);

        return new SubmitTransactionResponse(
                transaction.getTransactionId(),
                product.getProductName(),
                transaction.getAmount(),
                fraudResult.getRiskLevel(),
                fraudResult.getDecision(),
                fraudResult.getEvaluatedAt()
        );
    }

    // -------------------------------------------------------------------------
    // GET /api/assessments/{transactionId}
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public FraudAssessmentResponse getAssessment(Long transactionId) {
        FraudResult fraudResult = fraudResultRepository.findByTransaction_TransactionId(transactionId)
                .orElseThrow(() -> new BusinessException(
                        "No fraud assessment found for transactionId: " + transactionId,
                        HttpStatus.NOT_FOUND));

        Transaction tx = fraudResult.getTransaction();
        List<ScoringEngine.FiredRuleDetail> firedRules = buildFiredRulesFromEntity(fraudResult);
        return buildResponse(fraudResult, tx, tx.getProduct(), tx.getProduct().getCategory(),
                firedRules, fraudResult.getWhitelistedRules());
    }

    // -------------------------------------------------------------------------
    // GET /api/assessments/user/{customerId}
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<FraudAssessmentResponse> getAssessmentsForCustomer(Long customerId) {
        customerRepository.findById(customerId)
                .orElseThrow(() -> new BusinessException(
                        "Customer not found: " + customerId, HttpStatus.NOT_FOUND));

        return fraudResultRepository.findByTransaction_Customer_CustomerId(customerId).stream()
                .map(fr -> {
                    Transaction tx = fr.getTransaction();
                    return buildResponse(fr, tx, tx.getProduct(),
                            tx.getProduct().getCategory(), buildFiredRulesFromEntity(fr),
                            fr.getWhitelistedRules());
                })
                .collect(Collectors.toList());
    }

    // -------------------------------------------------------------------------
    // GET /api/assessments/flagged
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public Page<FraudAssessmentResponse> getFlaggedAssessments(Pageable pageable) {
        // Always sort by evaluatedAt descending — latest flagged transaction first.
        // Caller-supplied sort is overridden to ensure consistent ordering.
        Pageable sortedPageable = PageRequest.of(
                pageable.getPageNumber(),
                pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "evaluatedAt"));

        Page<FraudResult> page = fraudResultRepository.findByDecisionIn(
                List.of(
                        za.co.capitecbank.enums.Decision.FLAG,
                        za.co.capitecbank.enums.Decision.BLOCK),
                sortedPageable);

        List<FraudAssessmentResponse> content = page.getContent().stream()
                .map(fr -> {
                    Transaction tx = fr.getTransaction();
                    return buildResponse(fr, tx, tx.getProduct(),
                            tx.getProduct().getCategory(),
                            buildFiredRulesFromEntity(fr),
                            fr.getWhitelistedRules());
                })
                .collect(Collectors.toList());

        return new PageImpl<>(content, sortedPageable, page.getTotalElements());
    }

    // -------------------------------------------------------------------------
    // GET /api/rules/{categoryCode}
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public CategoryRuleResponse getRules(String categoryCode) {
        CategoryRule rule = categoryRuleRepository.findByCategory_CategoryCode(categoryCode.toUpperCase())
                .orElseThrow(() -> new BusinessException(
                        "No rules found for category code: " + categoryCode, HttpStatus.NOT_FOUND));
        return toCategoryRuleResponse(rule);
    }

    // -------------------------------------------------------------------------
    // PUT /api/rules/{categoryCode}
    // -------------------------------------------------------------------------

    @Transactional
    public CategoryRuleResponse updateRules(String categoryCode, UpdateCategoryRuleRequest req) {
        CategoryRule rule = categoryRuleRepository.findByCategory_CategoryCode(categoryCode.toUpperCase())
                .orElseThrow(() -> new BusinessException(
                        "No rules found for category code: " + categoryCode, HttpStatus.NOT_FOUND));

        rule.setAmountLimit(req.amountLimit());
        rule.setAmountPoints(req.amountPoints());
        rule.setFreqLimit(req.freqLimit());
        rule.setFreqPoints(req.freqPoints());
        rule.setVelocityLimit(req.velocityLimit());
        rule.setVelocityWindowMinutes(req.velocityWindowMinutes());
        rule.setVelocityPoints(req.velocityPoints());
        rule.setTimeStart(LocalTime.of(req.timeStartHour(), req.timeStartMinute()));
        rule.setTimeEnd(LocalTime.of(req.timeEndHour(), req.timeEndMinute()));
        rule.setTimePoints(req.timePoints());

        CategoryRule updated = categoryRuleRepository.save(rule);
        log.info("Category rules updated for categoryCode={}", categoryCode);
        return toCategoryRuleResponse(updated);
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    private FraudAssessmentResponse buildResponse(FraudResult fr, Transaction tx,
                                                   Product product, Category category,
                                                   List<ScoringEngine.FiredRuleDetail> firedRules,
                                                   List<String> whitelistedRules) {
        List<FraudAssessmentResponse.FiredRuleDetail> firedDtos = firedRules.stream()
                .map(d -> new FraudAssessmentResponse.FiredRuleDetail(d.rule(), d.points()))
                .collect(Collectors.toList());

        return new FraudAssessmentResponse(
                fr.getResultId(),
                tx.getTransactionId(),
                tx.getCustomer().getCustomerId(),
                product.getProductName(),
                category.getCategoryName(),
                tx.getAmount(),
                fr.getTotalScore(),
                fr.getRiskLevel(),
                fr.getDecision(),
                firedDtos,
                whitelistedRules,
                fr.getEvaluatedAt()
        );
    }

    private List<ScoringEngine.FiredRuleDetail> buildFiredRulesFromEntity(FraudResult fr) {
        // Reconstruct the fired-rule list from the boolean flags stored in the DB.
        // Points cannot be reconstructed without re-loading the rule, so we load them.
        List<ScoringEngine.FiredRuleDetail> details = new java.util.ArrayList<>();
        categoryRuleRepository.findByCategory_CategoryId(
                        fr.getTransaction().getProduct().getCategory().getCategoryId())
                .ifPresent(rule -> {
                    if (fr.isAmountFired())   details.add(new ScoringEngine.FiredRuleDetail("AMOUNT",   rule.getAmountPoints()));
                    if (fr.isFreqFired())     details.add(new ScoringEngine.FiredRuleDetail("FREQUENCY", rule.getFreqPoints()));
                    if (fr.isVelocityFired()) details.add(new ScoringEngine.FiredRuleDetail("VELOCITY", rule.getVelocityPoints()));
                    if (fr.isTimeFired())     details.add(new ScoringEngine.FiredRuleDetail("TIME",     rule.getTimePoints()));
                });
        // Profile rule points are fixed at 30 (Section 4)
        if (fr.isProfileFired()) details.add(new ScoringEngine.FiredRuleDetail("PROFILE", 30));
        return details;
    }

    private CategoryRuleResponse toCategoryRuleResponse(CategoryRule rule) {
        return new CategoryRuleResponse(
                rule.getRuleId(),
                rule.getCategory().getCategoryCode(),
                rule.getCategory().getCategoryName(),
                rule.getAmountLimit(),
                rule.getAmountPoints(),
                rule.getFreqLimit(),
                rule.getFreqPoints(),
                rule.getVelocityLimit(),
                rule.getVelocityWindowMinutes(),
                rule.getVelocityPoints(),
                rule.getTimeStart(),
                rule.getTimeEnd(),
                rule.getTimePoints()
        );
    }
}
