package za.co.capitecbank.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import za.co.capitecbank.dto.request.CreateCustomerRequest;
import za.co.capitecbank.entity.Customer;
import za.co.capitecbank.exception.BusinessException;
import za.co.capitecbank.repository.CustomerRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("CustomerService")
class CustomerServiceTest {

    @Mock private CustomerRepository customerRepository;

    @InjectMocks
    private CustomerService service;

    @Test
    @DisplayName("creates customer successfully when email is not taken")
    void creates_customer_successfully() {
        var request = new CreateCustomerRequest("Sipho Dlamini", "sipho@test.co.za", "0821234567");
        var saved = Customer.builder()
                .customerId(1L)
                .fullName("Sipho Dlamini")
                .email("sipho@test.co.za")
                .phone("0821234567")
                .createdAt(Instant.now())
                .build();

        when(customerRepository.findByEmail("sipho@test.co.za")).thenReturn(Optional.empty());
        when(customerRepository.save(any())).thenReturn(saved);

        var response = service.createCustomer(request);

        assertThat(response.customerId()).isEqualTo(1L);
        assertThat(response.fullName()).isEqualTo("Sipho Dlamini");
        assertThat(response.email()).isEqualTo("sipho@test.co.za");
    }

    @Test
    @DisplayName("throws CONFLICT when email is already registered")
    void throws_conflict_on_duplicate_email() {
        var request = new CreateCustomerRequest("Sipho Dlamini", "sipho@test.co.za", "0821234567");
        var existing = Customer.builder().customerId(1L).email("sipho@test.co.za").build();

        when(customerRepository.findByEmail("sipho@test.co.za")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.createCustomer(request))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getStatus())
                        .isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    @DisplayName("throws NOT_FOUND when customer does not exist")
    void throws_not_found_for_unknown_customer() {
        when(customerRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getCustomer(99L))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getStatus())
                        .isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    @DisplayName("returns all customers")
    void returns_all_customers() {
        var c1 = Customer.builder().customerId(1L).fullName("Sipho").email("sipho@test.co.za").createdAt(Instant.now()).build();
        var c2 = Customer.builder().customerId(2L).fullName("Naledi").email("naledi@test.co.za").createdAt(Instant.now()).build();

        when(customerRepository.findAll()).thenReturn(List.of(c1, c2));

        var result = service.getAllCustomers();

        assertThat(result).hasSize(2);
        assertThat(result).extracting("email")
                .containsExactlyInAnyOrder("sipho@test.co.za", "naledi@test.co.za");
    }
}
