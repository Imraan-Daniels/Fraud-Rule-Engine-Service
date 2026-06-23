package za.co.capitecbank.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import za.co.capitecbank.enums.Decision;
import za.co.capitecbank.enums.RiskLevel;

import java.math.BigDecimal;
import java.time.Instant;

@Schema(description = "Outcome of a submitted transaction — intentionally minimal to avoid exposing rule detail")
public record SubmitTransactionResponse(

        @Schema(description = "Transaction ID — use this to query the full assessment")
        Long transactionId,

        @Schema(description = "Product name")
        String productName,

        @Schema(description = "Transaction amount in ZAR")
        BigDecimal amount,

        @Schema(description = "Risk level assigned to this transaction")
        RiskLevel riskLevel,

        @Schema(description = "Action taken on this transaction")
        Decision decision,

        @Schema(description = "When the assessment was performed")
        Instant evaluatedAt
) {}
