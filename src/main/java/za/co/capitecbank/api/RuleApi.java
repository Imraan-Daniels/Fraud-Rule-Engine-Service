package za.co.capitecbank.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import za.co.capitecbank.dto.request.UpdateCategoryRuleRequest;
import za.co.capitecbank.dto.response.CategoryRuleResponse;

@Tag(name = "Rules", description = "View and update category fraud rules (admin)")
@RequestMapping("/api/rules")
public interface RuleApi {

    @Operation(summary = "View rules for a category")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Rules returned"),
            @ApiResponse(responseCode = "404", description = "Category code not found")
    })
    @GetMapping("/{categoryCode}")
    ResponseEntity<CategoryRuleResponse> getRules(
            @Parameter(description = "Category code (B, C, D, E)") @PathVariable String categoryCode);

    @Operation(
            summary = "Update rules for a category",
            description = "Admin endpoint: updates all thresholds and point values for a category rule"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Rules updated"),
            @ApiResponse(responseCode = "400", description = "Invalid rule values"),
            @ApiResponse(responseCode = "404", description = "Category code not found")
    })
    @PutMapping("/{categoryCode}")
    ResponseEntity<CategoryRuleResponse> updateRules(
            @Parameter(description = "Category code (B, C, D, E)") @PathVariable String categoryCode,
            @Valid @RequestBody UpdateCategoryRuleRequest request);
}
