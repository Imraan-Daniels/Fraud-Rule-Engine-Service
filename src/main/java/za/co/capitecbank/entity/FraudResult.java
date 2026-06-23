package za.co.capitecbank.entity;

import jakarta.persistence.*;
import lombok.*;
import za.co.capitecbank.enums.Decision;
import za.co.capitecbank.enums.RiskLevel;

import java.time.Instant;
import java.util.List;

@Entity
@Table(schema = "fraud_service", name = "fraud_results")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FraudResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "result_id")
    private Long resultId;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transaction_id", nullable = false, unique = true)
    private Transaction transaction;

    @Column(name = "total_score", nullable = false)
    private Integer totalScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_level", length = 10, nullable = false)
    private RiskLevel riskLevel;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision", length = 10, nullable = false)
    private Decision decision;

    @Column(name = "amount_fired", nullable = false)
    private boolean amountFired;

    @Column(name = "freq_fired", nullable = false)
    private boolean freqFired;

    @Column(name = "velocity_fired", nullable = false)
    private boolean velocityFired;

    @Column(name = "time_fired", nullable = false)
    private boolean timeFired;

    @Column(name = "profile_fired", nullable = false)
    private boolean profileFired;

    @Column(name = "whitelisted_rules", nullable = false, columnDefinition = "TEXT[]")
    private List<String> whitelistedRules;

    @Column(name = "evaluated_at", nullable = false)
    private Instant evaluatedAt;

    @PrePersist
    void prePersist() {
        evaluatedAt = Instant.now();
    }
}
