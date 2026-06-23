package za.co.capitecbank.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

@Schema(description = "Request to update thresholds and points for a category rule (admin only)")
public record UpdateCategoryRuleRequest(

        @NotNull
        @DecimalMin(value = "0.01")
        @Schema(description = "Amount threshold that triggers the amount rule", example = "200.00")
        BigDecimal amountLimit,

        @NotNull @Min(1)
        @Schema(description = "Points awarded when the amount rule fires", example = "40")
        Integer amountPoints,

        @NotNull @Min(1)
        @Schema(description = "Max daily transactions before frequency rule fires", example = "5")
        Integer freqLimit,

        @NotNull @Min(1)
        @Schema(description = "Points awarded when the frequency rule fires", example = "35")
        Integer freqPoints,

        @NotNull @Min(1)
        @Schema(description = "Transaction count within the window that triggers the velocity rule", example = "3")
        Integer velocityLimit,

        @NotNull @Min(1)
        @Schema(description = "Time window in minutes for the velocity rule", example = "10")
        Integer velocityWindowMinutes,

        @NotNull @Min(1)
        @Schema(description = "Points awarded when the velocity rule fires", example = "40")
        Integer velocityPoints,

        @NotNull @Min(0)
        @Schema(description = "Start hour (0–23) of the suspicious time window", example = "0")
        Integer timeStartHour,

        @NotNull @Min(0)
        @Schema(description = "Start minute (0–59) of the suspicious time window", example = "0")
        Integer timeStartMinute,

        @NotNull @Min(0)
        @Schema(description = "End hour (0–23) of the suspicious time window", example = "4")
        Integer timeEndHour,

        @NotNull @Min(0)
        @Schema(description = "End minute (0–59) of the suspicious time window", example = "0")
        Integer timeEndMinute,

        @NotNull @Min(1)
        @Schema(description = "Points awarded when the time rule fires", example = "25")
        Integer timePoints
) {}
