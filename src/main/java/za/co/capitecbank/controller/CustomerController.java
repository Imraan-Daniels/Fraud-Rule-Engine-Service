package za.co.capitecbank.controller;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import za.co.capitecbank.api.CustomerApi;
import za.co.capitecbank.dto.request.CreateCustomerRequest;
import za.co.capitecbank.dto.response.CustomerResponse;
import za.co.capitecbank.service.CustomerService;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class CustomerController implements CustomerApi {

    private static final Logger log = LoggerFactory.getLogger(CustomerController.class);

    private final CustomerService customerService;

    @Override
    public ResponseEntity<CustomerResponse> createCustomer(CreateCustomerRequest request) {
        log.info("POST /api/customers email={}", request.email());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(customerService.createCustomer(request));
    }

    @Override
    public ResponseEntity<CustomerResponse> getCustomer(Long customerId) {
        log.info("GET /api/customers/{}", customerId);
        return ResponseEntity.ok(customerService.getCustomer(customerId));
    }

    @Override
    public ResponseEntity<List<CustomerResponse>> getAllCustomers() {
        log.info("GET /api/customers");
        return ResponseEntity.ok(customerService.getAllCustomers());
    }
}
