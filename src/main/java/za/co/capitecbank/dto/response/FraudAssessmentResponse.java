package za.co.capitecbank.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import za.co.capitecbank.enums.Decision;
import za.co.capitecbank.enums.RiskLevel;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Schema(description = "Full fraud assessment result for a submitted transaction")
public record FraudAssessmentResponse(

        @Schema(description = "Fraud result ID")
        Long resultId,

        @Schema(description = "Transaction ID in the new scoring system")
        Long transactionId,

        @Schema(description = "Customer ID")
        Long customerId,

        @Schema(description = "Product name")
        String productName,

        @Schema(description = "Category name")
        String categoryName,

        @Schema(description = "Transaction amount in ZAR")
        BigDecimal amount,

        @Schema(description = "Accumulated fraud score (0–170)")
        Integer totalScore,

        @Schema(description = "Risk label derived from the score")
        RiskLevel riskLevel,

        @Schema(description = "Action to take based on the risk level")
        Decision decision,

        @Schema(description = "Which rules fired and contributed points to the score")
        List<FiredRuleDetail> firedRules,

        @Schema(description = "Rules that fired but were cancelled by behavioural whitelisting — behaviour was normal for this customer")
        List<String> whitelistedRules,

        @Schema(description = "When the assessment was performed")
        Instant evaluatedAt
) {
    @Schema(description = "Detail of a single rule that fired")
    public record FiredRuleDetail(
            @Schema(description = "Short rule name") String rule,
            @Schema(description = "Points this rule contributed") int points
    ) {}
}
