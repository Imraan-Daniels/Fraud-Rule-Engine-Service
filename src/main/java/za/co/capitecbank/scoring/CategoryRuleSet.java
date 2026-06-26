package za.co.capitecbank.scoring;

import za.co.capitecbank.entity.CategoryRule;

import java.math.BigDecimal;
import java.time.LocalTime;

public record CategoryRuleSet(
        BigDecimal amountLimit,
        int amountPoints,
        int freqLimit,
        int freqPoints,
        int velocityLimit,
        int velocityWindowMinutes,
        int velocityPoints,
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
                rule.getTimePoints());
    }
}
