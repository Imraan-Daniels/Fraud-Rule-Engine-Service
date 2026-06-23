package za.co.capitecbank.service;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import za.co.capitecbank.entity.Category;
import za.co.capitecbank.entity.Customer;
import za.co.capitecbank.entity.Transaction;
import za.co.capitecbank.entity.UserProfile;
import za.co.capitecbank.repository.TransactionRepository;
import za.co.capitecbank.repository.UserProfileRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Manages per-category behavioural profiles.
 *
 * Each customer has one profile row per category they have transacted in.
 * All averages, whitelist checks and deviation rules are scoped to that
 * specific category — ensuring a customer's Gambling behaviour never
 * influences their Travel or Bills scoring.
 */
@Service
@RequiredArgsConstructor
public class UserProfileService {

    private static final Logger log = LoggerFactory.getLogger(UserProfileService.class);

    // Amount deviation: amount > 3× category avg → +30 pts
    private static final BigDecimal DEVIATION_MULTIPLIER  = BigDecimal.valueOf(3);
    private static final int        PROFILE_RULE_POINTS   = 30;

    // Frequency deviation: today's count > 3× category avg daily → +30 pts
    private static final BigDecimal FREQ_DEVIATION_MULTIPLIER = BigDecimal.valueOf(3);
    private static final int        FREQ_DEVIATION_POINTS     = 30;

    // Whitelist: amount ≤ 2× category avg is normal for this customer
    private static final BigDecimal WHITELIST_AMOUNT_MULTIPLIER = BigDecimal.valueOf(2);

    // Whitelist: today's count ≤ 1.5× category avg daily is normal
    private static final BigDecimal WHITELIST_FREQ_MULTIPLIER = BigDecimal.valueOf(1.5);

    // Minimum distinct days in this category before any profile rule activates
    private static final long MIN_ACTIVE_DAYS = 3;

    private final UserProfileRepository profileRepository;
    private final TransactionRepository transactionRepository;

    // -------------------------------------------------------------------------
    // Profile load / create — scoped to customer + category
    // -------------------------------------------------------------------------

    @Transactional
    public UserProfile getOrCreateProfile(Customer customer, Category category) {
        return profileRepository
                .findByCustomer_CustomerIdAndCategory_CategoryId(
                        customer.getCustomerId(), category.getCategoryId())
                .orElseGet(() -> {
                    log.info("Creating new profile for customerId={} categoryCode={}",
                            customer.getCustomerId(), category.getCategoryCode());
                    return profileRepository.save(UserProfile.builder()
                            .customer(customer)
                            .category(category)
                            .avgTransactionAmount(BigDecimal.ZERO)
                            .avgDailyTransactions(BigDecimal.ZERO)
                            .usualHourStart(null)
                            .usualHourEnd(null)
                            .totalTransactions(0L)
                            .lastUpdated(Instant.now())
                            .build());
                });
    }

    // -------------------------------------------------------------------------
    // Deviation rules — fire when behaviour is unusual for this customer
    // in this specific category
    // -------------------------------------------------------------------------

    /**
     * Amount deviation: fires when the transaction amount exceeds 3× the
     * customer's average for this category.
     */
    public int evaluateProfileDeviation(UserProfile profile, BigDecimal transactionAmount) {
        if (!hasEnoughHistory(profile)) return 0;
        if (profile.getAvgTransactionAmount().compareTo(BigDecimal.ZERO) == 0) return 0;

        BigDecimal threshold = profile.getAvgTransactionAmount().multiply(DEVIATION_MULTIPLIER);
        if (transactionAmount.compareTo(threshold) > 0) {
            log.debug("Amount deviation fired for category={}: {} > 3×{} (+{})",
                    profile.getCategory().getCategoryCode(),
                    transactionAmount, profile.getAvgTransactionAmount(), PROFILE_RULE_POINTS);
            return PROFILE_RULE_POINTS;
        }
        return 0;
    }

    /**
     * Frequency deviation: fires when today's count exceeds 3× the customer's
     * average daily transactions for this category.
     */
    public int evaluateFrequencyDeviation(UserProfile profile, long todayCount) {
        if (!hasEnoughHistory(profile)) return 0;
        if (profile.getAvgDailyTransactions().compareTo(BigDecimal.ZERO) == 0) return 0;

        BigDecimal threshold = profile.getAvgDailyTransactions().multiply(FREQ_DEVIATION_MULTIPLIER);
        if (BigDecimal.valueOf(todayCount).compareTo(threshold) > 0) {
            log.debug("Frequency deviation fired for category={}: {} > 3×{} (+{})",
                    profile.getCategory().getCategoryCode(),
                    todayCount, profile.getAvgDailyTransactions(), FREQ_DEVIATION_POINTS);
            return FREQ_DEVIATION_POINTS;
        }
        return 0;
    }

    // -------------------------------------------------------------------------
    // Behavioural whitelisting — cancel category rule points when behaviour
    // is provably normal for this customer in this specific category
    // -------------------------------------------------------------------------

    /**
     * Returns true if the amount is within 2× the customer's category average —
     * this spend level is normal for them in this category.
     */
    public boolean isAmountWithinNormal(UserProfile profile, BigDecimal amount) {
        if (!hasEnoughHistory(profile)) return false;
        if (profile.getAvgTransactionAmount().compareTo(BigDecimal.ZERO) == 0) return false;

        BigDecimal ceiling = profile.getAvgTransactionAmount().multiply(WHITELIST_AMOUNT_MULTIPLIER);
        boolean withinNormal = amount.compareTo(ceiling) <= 0;
        if (withinNormal) {
            log.debug("Amount whitelisted for category={}: {} ≤ 2×{}",
                    profile.getCategory().getCategoryCode(),
                    amount, profile.getAvgTransactionAmount());
        }
        return withinNormal;
    }

    /**
     * Returns true if today's count is within 1.5× the customer's average daily
     * transactions for this category — this frequency is normal for them.
     */
    public boolean isFrequencyWithinNormal(UserProfile profile, long todayCount) {
        if (!hasEnoughHistory(profile)) return false;
        if (profile.getAvgDailyTransactions().compareTo(BigDecimal.ZERO) == 0) return false;

        BigDecimal ceiling = profile.getAvgDailyTransactions().multiply(WHITELIST_FREQ_MULTIPLIER);
        boolean withinNormal = BigDecimal.valueOf(todayCount).compareTo(ceiling) <= 0;
        if (withinNormal) {
            log.debug("Frequency whitelisted for category={}: {} ≤ 1.5×{}",
                    profile.getCategory().getCategoryCode(),
                    todayCount, profile.getAvgDailyTransactions());
        }
        return withinNormal;
    }

    /**
     * Returns true if the transaction hour is within the customer's known
     * active hours for this category.
     */
    public boolean isTimeWithinNormal(UserProfile profile, int transactionHour) {
        if (!hasEnoughHistory(profile)) return false;
        if (profile.getUsualHourStart() == null || profile.getUsualHourEnd() == null) return false;

        boolean withinNormal = transactionHour >= profile.getUsualHourStart()
                && transactionHour <= profile.getUsualHourEnd();
        if (withinNormal) {
            log.debug("Time whitelisted for category={}: hour={} in [{}, {}]",
                    profile.getCategory().getCategoryCode(),
                    transactionHour, profile.getUsualHourStart(), profile.getUsualHourEnd());
        }
        return withinNormal;
    }

    // -------------------------------------------------------------------------
    // Profile update — always called after scoring, win or lose
    // -------------------------------------------------------------------------

    @Transactional
    public void updateProfile(UserProfile profile, Transaction transaction) {
        long newCount = profile.getTotalTransactions() + 1;

        // Rolling average amount for this category
        BigDecimal newAvgAmount = profile.getAvgTransactionAmount()
                .multiply(BigDecimal.valueOf(profile.getTotalTransactions()))
                .add(transaction.getAmount())
                .divide(BigDecimal.valueOf(newCount), 2, RoundingMode.HALF_UP);

        // Average daily transactions for this category
        List<Transaction> categoryTxns = transactionRepository
                .findByCustomer_CustomerIdAndProduct_Category_CategoryId(
                        profile.getCustomer().getCustomerId(),
                        profile.getCategory().getCategoryId());
        BigDecimal newAvgDaily = calculateAvgDailyTransactions(categoryTxns, transaction);

        // Usual hour range for this category
        int txHour = transaction.getTransactionTime().atZone(ZoneOffset.UTC).getHour();
        Integer hourStart = profile.getUsualHourStart() == null
                ? txHour : Math.min(profile.getUsualHourStart(), txHour);
        Integer hourEnd = profile.getUsualHourEnd() == null
                ? txHour : Math.max(profile.getUsualHourEnd(), txHour);

        profile.setAvgTransactionAmount(newAvgAmount);
        profile.setAvgDailyTransactions(newAvgDaily);
        profile.setUsualHourStart(hourStart);
        profile.setUsualHourEnd(hourEnd);
        profile.setTotalTransactions(newCount);
        profile.setLastUpdated(Instant.now());

        profileRepository.save(profile);
        log.debug("Profile updated for customerId={} categoryCode={}: avgAmount={} avgDaily={} totalTxns={}",
                profile.getCustomer().getCustomerId(),
                profile.getCategory().getCategoryCode(),
                newAvgAmount, newAvgDaily, newCount);
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    private boolean hasEnoughHistory(UserProfile profile) {
        long activeDays = transactionRepository
                .countDistinctTransactionDaysByCustomerAndCategory(
                        profile.getCustomer().getCustomerId(),
                        profile.getCategory().getCategoryId());
        if (activeDays < MIN_ACTIVE_DAYS) {
            log.debug("Profile rules skipped for category={}: activeDays={} (minimum={})",
                    profile.getCategory().getCategoryCode(), activeDays, MIN_ACTIVE_DAYS);
            return false;
        }
        return true;
    }

    private BigDecimal calculateAvgDailyTransactions(List<Transaction> history, Transaction current) {
        List<Transaction> all = new java.util.ArrayList<>(history);
        boolean alreadyPresent = history.stream()
                .anyMatch(t -> t.getTransactionId() != null
                        && t.getTransactionId().equals(current.getTransactionId()));
        if (!alreadyPresent) all.add(current);

        Map<String, Long> perDay = all.stream()
                .collect(Collectors.groupingBy(
                        t -> t.getTransactionTime().atZone(ZoneOffset.UTC).toLocalDate().toString(),
                        Collectors.counting()));

        if (perDay.isEmpty()) return BigDecimal.ZERO;

        long totalTxns = perDay.values().stream().mapToLong(Long::longValue).sum();
        return BigDecimal.valueOf(totalTxns)
                .divide(BigDecimal.valueOf(perDay.size()), 2, RoundingMode.HALF_UP);
    }
}
