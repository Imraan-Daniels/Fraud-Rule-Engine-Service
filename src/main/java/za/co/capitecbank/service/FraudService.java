package za.co.capitecbank.service;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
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

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FraudService {

    private static final Logger log = LoggerFactory.getLogger(FraudService.class);

    private final CustomerRepository     customerRepository;
    private final ProductRepository      productRepository;
    private final CategoryRuleRepository categoryRuleRepository;
    private final TransactionRepository  transactionRepository;
    private final FraudResultRepository  fraudResultRepository;
    private final AuditLogRepository     auditLogRepository;
    private final UserProfileService     userProfileService;
    private final ScoringEngine          scoringEngine;

    @Transactional
    public SubmitTransactionResponse submitTransaction(SubmitTransactionRequest request) {
        log.info("Received transaction: customerId={} productId={} amount={}",
                request.customerId(), request.productId(), request.amount());

        Customer customer = customerRepository.findById(request.customerId())
                .orElseThrow(() -> new BusinessException(
                        "Customer not found: " + request.customerId(), HttpStatus.NOT_FOUND));

        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new BusinessException(
                        "Product not found: " + request.productId(), HttpStatus.NOT_FOUND));

        Category category = product.getCategory();

        CategoryRule ruleEntity = categoryRuleRepository
                .findByCategory_CategoryId(category.getCategoryId())
                .orElseThrow(() -> new BusinessException(
                        "No rules configured for category: " + category.getCategoryCode(),
                        HttpStatus.UNPROCESSABLE_ENTITY));

        CategoryRuleSet ruleSet = CategoryRuleSet.from(ruleEntity);
        ZonedDateTime txZdt = request.transactionTime().atZone(ZoneOffset.UTC);

        Transaction transaction = transactionRepository.save(Transaction.builder()
                .customer(customer)
                .product(product)
                .amount(request.amount())
                .transactionTime(request.transactionTime())
                .build());

        Instant dayStart = txZdt.truncatedTo(ChronoUnit.DAYS).toInstant();
        Instant dayEnd = dayStart.plus(1, ChronoUnit.DAYS);
        long freqCount = transactionRepository.countByCustomerAndCategoryToday(
                customer.getCustomerId(), category.getCategoryId(), dayStart, dayEnd);

        Instant windowStart = request.transactionTime()
                .minus(ruleSet.velocityWindowMinutes(), ChronoUnit.MINUTES);
        long velocityCount = transactionRepository.countByCustomerAndProductSince(
                customer.getCustomerId(), product.getProductId(), windowStart);

        UserProfile profile = userProfileService.getOrCreateProfile(customer, category);

        int profilePoints = userProfileService.evaluateProfileDeviation(profile, request.amount());
        boolean profileFired = profilePoints > 0;

        int freqDeviationPoints = userProfileService.evaluateFrequencyDeviation(profile, freqCount);
        boolean freqDeviationFired = freqDeviationPoints > 0;

        int txHour = txZdt.getHour();
        boolean amountWithinNormal    = userProfileService.isAmountWithinNormal(profile, request.amount());
        boolean frequencyWithinNormal = userProfileService.isFrequencyWithinNormal(profile, freqCount);
        boolean timeWithinNormal      = userProfileService.isTimeWithinNormal(profile, txHour);

        ScoringContext ctx = new ScoringContext(
                request.amount(), txZdt, freqCount, velocityCount,
                profileFired, profilePoints,
                freqDeviationFired, freqDeviationPoints,
                amountWithinNormal, frequencyWithinNormal, timeWithinNormal);

        ScoringResult result = scoringEngine.evaluate(ruleSet, ctx);

        log.info("Scoring result: transactionId={} score={} riskLevel={} decision={}",
                transaction.getTransactionId(), result.totalScore(), result.riskLevel(), result.decision());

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

        auditLogRepository.save(AuditLog.builder()
                .transaction(transaction)
                .fraudResult(fraudResult)
                .actionTaken(result.decision())
                .notificationSent(result.decision() == za.co.capitecbank.enums.Decision.BLOCK)
                .build());

        userProfileService.updateProfile(profile, transaction);

        return new SubmitTransactionResponse(
                transaction.getTransactionId(),
                product.getProductName(),
                transaction.getAmount(),
                fraudResult.getRiskLevel(),
                fraudResult.getDecision(),
                fraudResult.getEvaluatedAt());
    }

    @Transactional(readOnly = true)
    public FraudAssessmentResponse getAssessment(Long transactionId) {
        FraudResult fraudResult = fraudResultRepository.findByTransaction_TransactionId(transactionId)
                .orElseThrow(() -> new BusinessException(
                        "No fraud assessment found for transactionId: " + transactionId,
                        HttpStatus.NOT_FOUND));

        Transaction tx = fraudResult.getTransaction();
        return buildResponse(fraudResult, tx, tx.getProduct(), tx.getProduct().getCategory(),
                buildFiredRulesFromEntity(fraudResult), fraudResult.getWhitelistedRules());
    }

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

    @Transactional(readOnly = true)
    public Page<FraudAssessmentResponse> getFlaggedAssessments(Pageable pageable) {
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

    @Transactional(readOnly = true)
    public CategoryRuleResponse getRules(String categoryCode) {
        CategoryRule rule = categoryRuleRepository.findByCategory_CategoryCode(categoryCode.toUpperCase())
                .orElseThrow(() -> new BusinessException(
                        "No rules found for category code: " + categoryCode, HttpStatus.NOT_FOUND));
        return toCategoryRuleResponse(rule);
    }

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
                fr.getEvaluatedAt());
    }

    private List<ScoringEngine.FiredRuleDetail> buildFiredRulesFromEntity(FraudResult fr) {
        List<ScoringEngine.FiredRuleDetail> details = new java.util.ArrayList<>();
        categoryRuleRepository.findByCategory_CategoryId(
                        fr.getTransaction().getProduct().getCategory().getCategoryId())
                .ifPresent(rule -> {
                    if (fr.isAmountFired())   details.add(new ScoringEngine.FiredRuleDetail("AMOUNT",    rule.getAmountPoints()));
                    if (fr.isFreqFired())     details.add(new ScoringEngine.FiredRuleDetail("FREQUENCY", rule.getFreqPoints()));
                    if (fr.isVelocityFired()) details.add(new ScoringEngine.FiredRuleDetail("VELOCITY",  rule.getVelocityPoints()));
                    if (fr.isTimeFired())     details.add(new ScoringEngine.FiredRuleDetail("TIME",      rule.getTimePoints()));
                });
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
                rule.getTimePoints());
    }
}
