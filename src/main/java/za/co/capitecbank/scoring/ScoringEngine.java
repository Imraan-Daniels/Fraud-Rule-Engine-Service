package za.co.capitecbank.scoring;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import za.co.capitecbank.enums.Decision;
import za.co.capitecbank.enums.RiskLevel;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Core scoring logic. Category-agnostic: it receives a CategoryRuleSet and
 * a ScoringContext; it never queries the database or knows which category it
 * is evaluating.
 *
 * Two mechanisms run side by side:
 *
 *  1. Category rules fire independently and add points.
 *  2. Behavioural whitelisting cancels a rule's points when the behaviour
 *     is provably normal for this specific customer (requires 3+ active days).
 *
 * Additionally, a frequency deviation rule fires when today's count is
 * unusually high compared to the customer's personal daily average.
 *
 * Score ranges:
 *   0 –  50  → LOW    → PASS
 *  51 –  89  → MEDIUM → FLAG
 *  90 – 200  → HIGH   → BLOCK  (max raised to accommodate freq deviation)
 */
@Component
public class ScoringEngine {

    private static final Logger log = LoggerFactory.getLogger(ScoringEngine.class);

    private static final int LOW_MAX    = 50;
    private static final int MEDIUM_MAX = 89;

    // -------------------------------------------------------------------------
    // Context passed in by FraudService — engine never calls the DB itself
    // -------------------------------------------------------------------------

    public record ScoringContext(
            BigDecimal amount,
            ZonedDateTime transactionTime,
            long dailyFrequencyCount,       // count in same category today
            long velocityCount,             // count in velocity window on same product

            // Profile amount deviation (5th rule)
            boolean profileRuleFired,
            int profilePoints,

            // Profile frequency deviation
            boolean freqDeviationFired,
            int freqDeviationPoints,

            // Behavioural whitelist flags — true means this behaviour is normal
            boolean amountWithinNormal,     // cancels amount rule points
            boolean frequencyWithinNormal,  // cancels frequency rule points
            boolean timeWithinNormal        // cancels time rule points
    ) {}

    // -------------------------------------------------------------------------
    // Result returned to FraudService
    // -------------------------------------------------------------------------

    public record ScoringResult(
            int totalScore,
            RiskLevel riskLevel,
            Decision decision,
            boolean amountFired,
            boolean freqFired,
            boolean velocityFired,
            boolean timeFired,
            boolean profileFired,
            List<FiredRuleDetail> firedRules,
            List<String> whitelistedRules   // rules that fired but were cancelled
    ) {}

    public record FiredRuleDetail(String rule, int points) {}

    // -------------------------------------------------------------------------
    // Core evaluation
    // -------------------------------------------------------------------------

    public ScoringResult evaluate(CategoryRuleSet ruleSet, ScoringContext ctx) {
        int score = 0;
        boolean amountFired   = false;
        boolean freqFired     = false;
        boolean velocityFired = false;
        boolean timeFired     = false;

        List<FiredRuleDetail> fired       = new ArrayList<>();
        List<String>          whitelisted = new ArrayList<>();

        // Rule 1: Amount
        if (ctx.amount().compareTo(ruleSet.amountLimit()) > 0) {
            if (ctx.amountWithinNormal()) {
                // Triggered but cancelled — normal behaviour for this customer
                whitelisted.add("AMOUNT");
                log.debug("Amount rule triggered but whitelisted (normal for this customer)");
            } else {
                amountFired = true;
                score += ruleSet.amountPoints();
                fired.add(new FiredRuleDetail("AMOUNT", ruleSet.amountPoints()));
                log.debug("Amount rule fired: {} > {} (+{})",
                        ctx.amount(), ruleSet.amountLimit(), ruleSet.amountPoints());
            }
        }

        // Rule 2: Frequency
        if (ctx.dailyFrequencyCount() > ruleSet.freqLimit()) {
            if (ctx.frequencyWithinNormal()) {
                whitelisted.add("FREQUENCY");
                log.debug("Frequency rule triggered but whitelisted (normal for this customer)");
            } else {
                freqFired = true;
                score += ruleSet.freqPoints();
                fired.add(new FiredRuleDetail("FREQUENCY", ruleSet.freqPoints()));
                log.debug("Frequency rule fired: {} > {} (+{})",
                        ctx.dailyFrequencyCount(), ruleSet.freqLimit(), ruleSet.freqPoints());
            }
        }

        // Rule 3: Velocity (no whitelist — sudden burst is always suspicious)
        if (ctx.velocityCount() >= ruleSet.velocityLimit()) {
            velocityFired = true;
            score += ruleSet.velocityPoints();
            fired.add(new FiredRuleDetail("VELOCITY", ruleSet.velocityPoints()));
            log.debug("Velocity rule fired: {} >= {} (+{})",
                    ctx.velocityCount(), ruleSet.velocityLimit(), ruleSet.velocityPoints());
        }

        // Rule 4: Time-of-day
        LocalTime txTime = ctx.transactionTime().withZoneSameInstant(ZoneOffset.UTC).toLocalTime();
        if (isWithinSuspiciousWindow(txTime, ruleSet.timeStart(), ruleSet.timeEnd())) {
            if (ctx.timeWithinNormal()) {
                whitelisted.add("TIME");
                log.debug("Time rule triggered but whitelisted (normal hours for this customer)");
            } else {
                timeFired = true;
                score += ruleSet.timePoints();
                fired.add(new FiredRuleDetail("TIME", ruleSet.timePoints()));
                log.debug("Time rule fired: {} in [{}, {}] (+{})",
                        txTime, ruleSet.timeStart(), ruleSet.timeEnd(), ruleSet.timePoints());
            }
        }

        // Rule 5: Profile amount deviation
        if (ctx.profileRuleFired()) {
            score += ctx.profilePoints();
            fired.add(new FiredRuleDetail("PROFILE_AMOUNT", ctx.profilePoints()));
            log.debug("Profile amount deviation fired (+{})", ctx.profilePoints());
        }

        // Rule 6: Profile frequency deviation
        if (ctx.freqDeviationFired()) {
            score += ctx.freqDeviationPoints();
            fired.add(new FiredRuleDetail("PROFILE_FREQUENCY", ctx.freqDeviationPoints()));
            log.debug("Profile frequency deviation fired (+{})", ctx.freqDeviationPoints());
        }

        RiskLevel riskLevel = classifyRisk(score);
        Decision  decision  = toDecision(riskLevel);

        log.info("Scoring complete: score={} riskLevel={} decision={} fired={} whitelisted={}",
                score, riskLevel, decision,
                fired.stream().map(FiredRuleDetail::rule).toList(),
                whitelisted);

        return new ScoringResult(score, riskLevel, decision,
                amountFired, freqFired, velocityFired, timeFired,
                ctx.profileRuleFired() || ctx.freqDeviationFired(),
                fired, whitelisted);
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    private RiskLevel classifyRisk(int score) {
        if (score <= LOW_MAX)    return RiskLevel.LOW;
        if (score <= MEDIUM_MAX) return RiskLevel.MEDIUM;
        return RiskLevel.HIGH;
    }

    private Decision toDecision(RiskLevel riskLevel) {
        return switch (riskLevel) {
            case LOW    -> Decision.PASS;
            case MEDIUM -> Decision.FLAG;
            case HIGH   -> Decision.BLOCK;
        };
    }

    private boolean isWithinSuspiciousWindow(LocalTime time, LocalTime start, LocalTime end) {
        if (!start.isAfter(end)) {
            return !time.isBefore(start) && time.isBefore(end);
        }
        return !time.isBefore(start) || time.isBefore(end);
    }
}
