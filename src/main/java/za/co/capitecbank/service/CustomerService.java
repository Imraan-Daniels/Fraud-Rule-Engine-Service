package za.co.capitecbank.service;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import za.co.capitecbank.dto.request.CreateCustomerRequest;
import za.co.capitecbank.dto.response.CustomerResponse;
import za.co.capitecbank.entity.Customer;
import za.co.capitecbank.exception.BusinessException;
import za.co.capitecbank.repository.CustomerRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CustomerService {

    private static final Logger log = LoggerFactory.getLogger(CustomerService.class);

    private final CustomerRepository customerRepository;

    @Transactional
    public CustomerResponse createCustomer(CreateCustomerRequest request) {
        customerRepository.findByEmail(request.email()).ifPresent(existing -> {
            throw new BusinessException(
                    "A customer with email " + request.email() + " already exists",
                    HttpStatus.CONFLICT);
        });

        Customer customer = customerRepository.save(Customer.builder()
                .fullName(request.fullName())
                .email(request.email())
                .phone(request.phone())
                .build());

        // Profile rows are created lazily on first transaction per category
        // by UserProfileService.getOrCreateProfile(customer, category)
        log.info("New customer registered: customerId={} email={}",
                customer.getCustomerId(), customer.getEmail());
        return toResponse(customer);
    }

    @Transactional(readOnly = true)
    public CustomerResponse getCustomer(Long customerId) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new BusinessException(
                        "Customer not found: " + customerId, HttpStatus.NOT_FOUND));
        return toResponse(customer);
    }

    @Transactional(readOnly = true)
    public List<CustomerResponse> getAllCustomers() {
        return customerRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    private CustomerResponse toResponse(Customer c) {
        return new CustomerResponse(
                c.getCustomerId(),
                c.getFullName(),
                c.getEmail(),
                c.getPhone(),
                c.getCreatedAt()
        );
    }
}
