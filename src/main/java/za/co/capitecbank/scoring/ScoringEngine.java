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

@Component
public class ScoringEngine {

    private static final Logger log = LoggerFactory.getLogger(ScoringEngine.class);

    private static final int LOW_MAX    = 50;
    private static final int MEDIUM_MAX = 89;

    public record ScoringContext(
            BigDecimal amount,
            ZonedDateTime transactionTime,
            long dailyFrequencyCount,
            long velocityCount,
            boolean profileRuleFired,
            int profilePoints,
            boolean freqDeviationFired,
            int freqDeviationPoints,
            boolean amountWithinNormal,
            boolean frequencyWithinNormal,
            boolean timeWithinNormal
    ) {}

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
            List<String> whitelistedRules
    ) {}

    public record FiredRuleDetail(String rule, int points) {}

    public ScoringResult evaluate(CategoryRuleSet ruleSet, ScoringContext ctx) {
        int score = 0;
        boolean amountFired   = false;
        boolean freqFired     = false;
        boolean velocityFired = false;
        boolean timeFired     = false;

        List<FiredRuleDetail> fired       = new ArrayList<>();
        List<String>          whitelisted = new ArrayList<>();

        if (ctx.amount().compareTo(ruleSet.amountLimit()) > 0) {
            if (ctx.amountWithinNormal()) {
                whitelisted.add("AMOUNT");
            } else {
                amountFired = true;
                score += ruleSet.amountPoints();
                fired.add(new FiredRuleDetail("AMOUNT", ruleSet.amountPoints()));
                log.debug("Amount rule fired: {} > {} (+{})",
                        ctx.amount(), ruleSet.amountLimit(), ruleSet.amountPoints());
            }
        }

        if (ctx.dailyFrequencyCount() > ruleSet.freqLimit()) {
            if (ctx.frequencyWithinNormal()) {
                whitelisted.add("FREQUENCY");
            } else {
                freqFired = true;
                score += ruleSet.freqPoints();
                fired.add(new FiredRuleDetail("FREQUENCY", ruleSet.freqPoints()));
                log.debug("Frequency rule fired: {} > {} (+{})",
                        ctx.dailyFrequencyCount(), ruleSet.freqLimit(), ruleSet.freqPoints());
            }
        }

        // Velocity has no whitelist — a sudden burst is always suspicious regardless of history
        if (ctx.velocityCount() >= ruleSet.velocityLimit()) {
            velocityFired = true;
            score += ruleSet.velocityPoints();
            fired.add(new FiredRuleDetail("VELOCITY", ruleSet.velocityPoints()));
            log.debug("Velocity rule fired: {} >= {} (+{})",
                    ctx.velocityCount(), ruleSet.velocityLimit(), ruleSet.velocityPoints());
        }

        LocalTime txTime = ctx.transactionTime().withZoneSameInstant(ZoneOffset.UTC).toLocalTime();
        if (isWithinSuspiciousWindow(txTime, ruleSet.timeStart(), ruleSet.timeEnd())) {
            if (ctx.timeWithinNormal()) {
                whitelisted.add("TIME");
            } else {
                timeFired = true;
                score += ruleSet.timePoints();
                fired.add(new FiredRuleDetail("TIME", ruleSet.timePoints()));
                log.debug("Time rule fired: {} in [{}, {}] (+{})",
                        txTime, ruleSet.timeStart(), ruleSet.timeEnd(), ruleSet.timePoints());
            }
        }

        if (ctx.profileRuleFired()) {
            score += ctx.profilePoints();
            fired.add(new FiredRuleDetail("PROFILE_AMOUNT", ctx.profilePoints()));
            log.debug("Profile amount deviation fired (+{})", ctx.profilePoints());
        }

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
