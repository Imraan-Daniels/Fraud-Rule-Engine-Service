package za.co.capitecbank.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import za.co.capitecbank.entity.Customer;

import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByEmail(String email);
}
