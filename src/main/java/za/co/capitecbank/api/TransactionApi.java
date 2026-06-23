package za.co.capitecbank.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import za.co.capitecbank.dto.request.SubmitTransactionRequest;
import za.co.capitecbank.dto.response.SubmitTransactionResponse;

@Tag(name = "Transactions", description = "Submit transactions for fraud scoring")
@RequestMapping("/api/transactions")
public interface TransactionApi {

    @Operation(
            summary = "Submit a transaction",
            description = "Evaluates a transaction against all 5 fraud rules and returns the full scoring result"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Transaction scored successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid request payload"),
            @ApiResponse(responseCode = "404", description = "Customer or product not found"),
            @ApiResponse(responseCode = "422", description = "No rules configured for the product's category")
    })
    @PostMapping
    ResponseEntity<SubmitTransactionResponse> submit(@Valid @RequestBody SubmitTransactionRequest request);
}
