package za.co.capitecbank.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;

@Schema(description = "Request to submit a transaction for fraud scoring")
public record SubmitTransactionRequest(

        @NotNull
        @Schema(description = "ID of the customer making the transaction", example = "1")
        Long customerId,

        @NotNull
        @Schema(description = "ID of the product being purchased", example = "1")
        Integer productId,

        @NotNull
        @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
        @Schema(description = "Transaction amount in ZAR", example = "250.00")
        BigDecimal amount,

        @NotNull
        @Schema(description = "When the transaction occurred (ISO-8601 UTC)", example = "2026-06-22T14:30:00Z")
        Instant transactionTime
) {}
