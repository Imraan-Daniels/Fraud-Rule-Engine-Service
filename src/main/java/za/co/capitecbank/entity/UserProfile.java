package za.co.capitecbank.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
    schema = "fraud_service",
    name = "user_profiles",
    uniqueConstraints = @UniqueConstraint(columnNames = {"customer_id", "category_id"})
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "profile_id")
    private Long profileId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(name = "avg_transaction_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal avgTransactionAmount;

    @Column(name = "avg_daily_transactions", nullable = false, precision = 8, scale = 2)
    private BigDecimal avgDailyTransactions;

    @Column(name = "usual_hour_start")
    private Integer usualHourStart;

    @Column(name = "usual_hour_end")
    private Integer usualHourEnd;

    @Column(name = "total_transactions", nullable = false)
    private Long totalTransactions;

    @Column(name = "last_updated", nullable = false)
    private Instant lastUpdated;
}
