package za.co.capitecbank.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import za.co.capitecbank.entity.Transaction;

import java.time.Instant;
import java.util.List;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    @Query("""
            SELECT COUNT(t) FROM Transaction t
            WHERE t.customer.customerId = :customerId
              AND t.product.category.categoryId = :categoryId
              AND t.transactionTime >= :dayStart
              AND t.transactionTime < :dayEnd
            """)
    long countByCustomerAndCategoryToday(
            @Param("customerId") Long customerId,
            @Param("categoryId") Integer categoryId,
            @Param("dayStart") Instant dayStart,
            @Param("dayEnd") Instant dayEnd);

    @Query("""
            SELECT COUNT(t) FROM Transaction t
            WHERE t.customer.customerId = :customerId
              AND t.product.productId = :productId
              AND t.transactionTime >= :windowStart
            """)
    long countByCustomerAndProductSince(
            @Param("customerId") Long customerId,
            @Param("productId") Integer productId,
            @Param("windowStart") Instant windowStart);

    List<Transaction> findByCustomer_CustomerId(Long customerId);

    @Query("""
            SELECT COUNT(DISTINCT CAST(t.transactionTime AS LocalDate))
            FROM Transaction t
            WHERE t.customer.customerId = :customerId
              AND t.product.category.categoryId = :categoryId
            """)
    long countDistinctTransactionDaysByCustomerAndCategory(
            @Param("customerId") Long customerId,
            @Param("categoryId") Integer categoryId);

    List<Transaction> findByCustomer_CustomerIdAndProduct_Category_CategoryId(
            Long customerId, Integer categoryId);
}
