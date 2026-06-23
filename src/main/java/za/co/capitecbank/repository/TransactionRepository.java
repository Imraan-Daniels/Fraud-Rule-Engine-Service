package za.co.capitecbank.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import za.co.capitecbank.entity.Transaction;

import java.time.Instant;
import java.util.List;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    /**
     * Frequency rule: count transactions by the same customer in the same category
     * within the current calendar day (UTC).
     */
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

    /**
     * Velocity rule: count transactions by the same customer on the same product
     * within the last N minutes.
     */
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

    /**
     * User profile service: fetch all transactions for a customer for rolling average.
     */
    List<Transaction> findByCustomer_CustomerId(Long customerId);

    /**
     * Profile rule gate: count how many distinct calendar days (UTC) a customer
     * has transacted in a specific category. Profile rules only fire once this
     * reaches 3+ — ensuring averages reflect real behavioural history.
     */
    @Query("""
            SELECT COUNT(DISTINCT CAST(t.transactionTime AS LocalDate))
            FROM Transaction t
            WHERE t.customer.customerId = :customerId
              AND t.product.category.categoryId = :categoryId
            """)
    long countDistinctTransactionDaysByCustomerAndCategory(
            @Param("customerId") Long customerId,
            @Param("categoryId") Integer categoryId);

    /**
     * Profile update: fetch all transactions for a customer in a specific category.
     */
    List<Transaction> findByCustomer_CustomerIdAndProduct_Category_CategoryId(
            Long customerId, Integer categoryId);
}
