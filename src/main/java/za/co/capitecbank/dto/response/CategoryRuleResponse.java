package za.co.capitecbank.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalTime;

@Schema(description = "Current fraud rules configured for a product category")
public record CategoryRuleResponse(

        @Schema(description = "Rule ID in the database")
        Integer ruleId,

        @Schema(description = "Category code (B, C, D, E)")
        String categoryCode,

        @Schema(description = "Category name")
        String categoryName,

        @Schema(description = "Amount threshold above which the amount rule fires")
        BigDecimal amountLimit,

        @Schema(description = "Points added when the amount rule fires")
        Integer amountPoints,

        @Schema(description = "Max daily transaction count before the frequency rule fires")
        Integer freqLimit,

        @Schema(description = "Points added when the frequency rule fires")
        Integer freqPoints,

        @Schema(description = "Transaction count within the window before the velocity rule fires")
        Integer velocityLimit,

        @Schema(description = "Time window (minutes) observed by the velocity rule")
        Integer velocityWindowMinutes,

        @Schema(description = "Points added when the velocity rule fires")
        Integer velocityPoints,

        @Schema(description = "Start of the suspicious time window")
        LocalTime timeStart,

        @Schema(description = "End of the suspicious time window")
        LocalTime timeEnd,

        @Schema(description = "Points added when the time rule fires")
        Integer timePoints
) {}
