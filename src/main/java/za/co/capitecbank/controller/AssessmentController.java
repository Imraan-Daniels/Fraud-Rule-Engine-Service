package za.co.capitecbank.controller;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import za.co.capitecbank.api.AssessmentApi;
import za.co.capitecbank.dto.response.FraudAssessmentResponse;
import za.co.capitecbank.service.FraudService;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class AssessmentController implements AssessmentApi {

    private static final Logger log = LoggerFactory.getLogger(AssessmentController.class);

    private final FraudService fraudService;

    @Override
    public ResponseEntity<FraudAssessmentResponse> getByTransaction(Long transactionId) {
        log.info("GET /api/assessments/{}", transactionId);
        return ResponseEntity.ok(fraudService.getAssessment(transactionId));
    }

    @Override
    public ResponseEntity<List<FraudAssessmentResponse>> getByCustomer(Long customerId) {
        log.info("GET /api/assessments/user/{}", customerId);
        return ResponseEntity.ok(fraudService.getAssessmentsForCustomer(customerId));
    }

    @Override
    public ResponseEntity<List<FraudAssessmentResponse>> getFlagged() {
        log.info("GET /api/assessments/flagged");
        return ResponseEntity.ok(fraudService.getFlaggedAssessments());
    }
}
