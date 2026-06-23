package za.co.capitecbank.controller;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import za.co.capitecbank.api.RuleApi;
import za.co.capitecbank.dto.request.UpdateCategoryRuleRequest;
import za.co.capitecbank.dto.response.CategoryRuleResponse;
import za.co.capitecbank.service.FraudService;

@RestController
@RequiredArgsConstructor
public class RuleController implements RuleApi {

    private static final Logger log = LoggerFactory.getLogger(RuleController.class);

    private final FraudService fraudService;

    @Override
    public ResponseEntity<CategoryRuleResponse> getRules(String categoryCode) {
        log.info("GET /api/rules/{}", categoryCode);
        return ResponseEntity.ok(fraudService.getRules(categoryCode));
    }

    @Override
    public ResponseEntity<CategoryRuleResponse> updateRules(String categoryCode,
                                                             UpdateCategoryRuleRequest request) {
        log.info("PUT /api/rules/{}", categoryCode);
        return ResponseEntity.ok(fraudService.updateRules(categoryCode, request));
    }
}
