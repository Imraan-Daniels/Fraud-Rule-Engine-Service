package za.co.capitecbank.scoring;

import za.co.capitecbank.entity.CategoryRule;

import java.math.BigDecimal;
import java.time.LocalTime;

/**
 * Plain POJO loaded from a CategoryRule entity and passed to the ScoringEngine.
 * The engine never references the entity or JPA directly, keeping it category-agnostic.
 */
public record CategoryRuleSet(

        // Amount rule
        BigDecimal amountLimit,
        int amountPoints,

        // Frequency rule (daily count per category)
        int freqLimit,
        int freqPoints,

        // Velocity rule (count within a rolling time window on the same product)
        int velocityLimit,
        int velocityWindowMinutes,
        int velocityPoints,

        // Time-of-day rule
        LocalTime timeStart,
        LocalTime timeEnd,
        int timePoints
) {
    public static CategoryRuleSet from(CategoryRule rule) {
        return new CategoryRuleSet(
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
