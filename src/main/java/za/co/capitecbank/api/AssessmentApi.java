package za.co.capitecbank.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import za.co.capitecbank.dto.response.FraudAssessmentResponse;

import java.util.List;

@Tag(name = "Assessments", description = "Query fraud assessment results")
@RequestMapping("/api/assessments")
public interface AssessmentApi {

    @Operation(summary = "Get fraud assessment by transaction ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Assessment found"),
            @ApiResponse(responseCode = "404", description = "No assessment found for this transaction")
    })
    @GetMapping("/{transactionId}")
    ResponseEntity<FraudAssessmentResponse> getByTransaction(
            @Parameter(description = "Transaction ID") @PathVariable Long transactionId);

    @Operation(summary = "Get all fraud assessments for a customer")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "List of assessments (may be empty)"),
            @ApiResponse(responseCode = "404", description = "Customer not found")
    })
    @GetMapping("/user/{customerId}")
    ResponseEntity<List<FraudAssessmentResponse>> getByCustomer(
            @Parameter(description = "Customer ID") @PathVariable Long customerId);

    @Operation(
            summary = "Get all flagged and blocked transactions",
            description = "Returns paginated assessments with decision FLAG (MEDIUM) or BLOCK (HIGH). Latest transactions appear first.")
    @ApiResponse(responseCode = "200", description = "Paginated list of flagged and blocked assessments")
    @GetMapping("/flagged")
    ResponseEntity<Page<FraudAssessmentResponse>> getFlagged(@ParameterObject Pageable pageable);
}
