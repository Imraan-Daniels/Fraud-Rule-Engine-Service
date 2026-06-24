package za.co.capitecbank.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import za.co.capitecbank.entity.FraudResult;
import za.co.capitecbank.enums.Decision;

import java.util.List;
import java.util.Optional;

public interface FraudResultRepository extends JpaRepository<FraudResult, Long> {

    Optional<FraudResult> findByTransaction_TransactionId(Long transactionId);

    List<FraudResult> findByTransaction_Customer_CustomerId(Long customerId);

    Page<FraudResult> findByDecisionIn(List<Decision> decisions, Pageable pageable);
}
