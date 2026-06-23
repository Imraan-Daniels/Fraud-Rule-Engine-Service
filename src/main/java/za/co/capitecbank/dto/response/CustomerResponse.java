package za.co.capitecbank.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "Customer details")
public record CustomerResponse(

        @Schema(description = "Customer ID — use this in POST /api/transactions")
        Long customerId,

        @Schema(description = "Customer full name")
        String fullName,

        @Schema(description = "Customer email address")
        String email,

        @Schema(description = "Customer phone number")
        String phone,

        @Schema(description = "When the customer was registered")
        Instant createdAt
) {}
