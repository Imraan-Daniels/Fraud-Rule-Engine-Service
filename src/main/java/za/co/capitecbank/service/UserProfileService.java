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

@Service
@RequiredArgsConstructor
public class UserProfileService {

    private static final Logger log = LoggerFactory.getLogger(UserProfileService.class);

    private static final BigDecimal DEVIATION_MULTIPLIER        = BigDecimal.valueOf(3);
    private static final int        PROFILE_RULE_POINTS         = 30;
    private static final BigDecimal FREQ_DEVIATION_MULTIPLIER   = BigDecimal.valueOf(3);
    private static final int        FREQ_DEVIATION_POINTS       = 30;
    private static final BigDecimal WHITELIST_AMOUNT_MULTIPLIER = BigDecimal.valueOf(2);
    private static final BigDecimal WHITELIST_FREQ_MULTIPLIER   = BigDecimal.valueOf(1.5);
    private static final long       MIN_ACTIVE_DAYS             = 3;

    private final UserProfileRepository profileRepository;
    private final TransactionRepository transactionRepository;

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

    public boolean isAmountWithinNormal(UserProfile profile, BigDecimal amount) {
        if (!hasEnoughHistory(profile)) return false;
        if (profile.getAvgTransactionAmount().compareTo(BigDecimal.ZERO) == 0) return false;

        BigDecimal ceiling = profile.getAvgTransactionAmount().multiply(WHITELIST_AMOUNT_MULTIPLIER);
        boolean withinNormal = amount.compareTo(ceiling) <= 0;
        if (withinNormal) {
            log.debug("Amount whitelisted for category={}: {} ≤ 2×{}",
                    profile.getCategory().getCategoryCode(), amount, profile.getAvgTransactionAmount());
        }
        return withinNormal;
    }

    public boolean isFrequencyWithinNormal(UserProfile profile, long todayCount) {
        if (!hasEnoughHistory(profile)) return false;
        if (profile.getAvgDailyTransactions().compareTo(BigDecimal.ZERO) == 0) return false;

        BigDecimal ceiling = profile.getAvgDailyTransactions().multiply(WHITELIST_FREQ_MULTIPLIER);
        boolean withinNormal = BigDecimal.valueOf(todayCount).compareTo(ceiling) <= 0;
        if (withinNormal) {
            log.debug("Frequency whitelisted for category={}: {} ≤ 1.5×{}",
                    profile.getCategory().getCategoryCode(), todayCount, profile.getAvgDailyTransactions());
        }
        return withinNormal;
    }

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

    @Transactional
    public void updateProfile(UserProfile profile, Transaction transaction) {
        long newCount = profile.getTotalTransactions() + 1;

        BigDecimal newAvgAmount = profile.getAvgTransactionAmount()
                .multiply(BigDecimal.valueOf(profile.getTotalTransactions()))
                .add(transaction.getAmount())
                .divide(BigDecimal.valueOf(newCount), 2, RoundingMode.HALF_UP);

        List<Transaction> categoryTxns = transactionRepository
                .findByCustomer_CustomerIdAndProduct_Category_CategoryId(
                        profile.getCustomer().getCustomerId(),
                        profile.getCategory().getCategoryId());
        BigDecimal newAvgDaily = calculateAvgDailyTransactions(categoryTxns, transaction);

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

    private boolean hasEnoughHistory(UserProfile profile) {
        long activeDays = transactionRepository.countDistinctTransactionDaysByCustomerAndCategory(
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
