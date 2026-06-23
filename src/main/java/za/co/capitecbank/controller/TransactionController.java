package za.co.capitecbank.controller;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import za.co.capitecbank.api.TransactionApi;
import za.co.capitecbank.dto.request.SubmitTransactionRequest;
import za.co.capitecbank.dto.response.SubmitTransactionResponse;
import za.co.capitecbank.service.FraudService;

@RestController
@RequiredArgsConstructor
public class TransactionController implements TransactionApi {

    private static final Logger log = LoggerFactory.getLogger(TransactionController.class);

    private final FraudService fraudService;

    @Override
    public ResponseEntity<SubmitTransactionResponse> submit(SubmitTransactionRequest request) {
        log.info("POST /api/transactions customerId={} productId={} amount={}",
                request.customerId(), request.productId(), request.amount());
        return ResponseEntity.ok(fraudService.submitTransaction(request));
    }
}
