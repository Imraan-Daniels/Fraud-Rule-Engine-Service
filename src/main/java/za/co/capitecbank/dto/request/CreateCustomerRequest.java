package za.co.capitecbank.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Request to register a new customer")
public record CreateCustomerRequest(

        @NotBlank
        @Schema(description = "Customer full name", example = "Thabo Nkosi")
        String fullName,

        @NotBlank
        @Email(message = "Must be a valid email address")
        @Schema(description = "Customer email address", example = "thabo.nkosi@test.co.za")
        String email,

        @Schema(description = "Customer phone number", example = "0811234567")
        String phone
) {}
