package za.co.capitecbank.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import za.co.capitecbank.dto.request.CreateCustomerRequest;
import za.co.capitecbank.dto.response.CustomerResponse;

import java.util.List;

@Tag(name = "Customers", description = "Register and retrieve customers")
@RequestMapping("/api/customers")
public interface CustomerApi {

    @Operation(summary = "Register a new customer",
               description = "Creates the customer and initialises a blank fraud profile")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Customer created"),
            @ApiResponse(responseCode = "400", description = "Invalid request payload"),
            @ApiResponse(responseCode = "409", description = "Email already registered")
    })
    @PostMapping
    ResponseEntity<CustomerResponse> createCustomer(@Valid @RequestBody CreateCustomerRequest request);

    @Operation(summary = "Get a customer by ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Customer found"),
            @ApiResponse(responseCode = "404", description = "Customer not found")
    })
    @GetMapping("/{customerId}")
    ResponseEntity<CustomerResponse> getCustomer(
            @Parameter(description = "Customer ID") @PathVariable Long customerId);

    @Operation(summary = "Get all customers")
    @ApiResponse(responseCode = "200", description = "List of all customers")
    @GetMapping
    ResponseEntity<List<CustomerResponse>> getAllCustomers();
}
