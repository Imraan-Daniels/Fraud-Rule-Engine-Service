package za.co.capitecbank.entity;

import jakarta.persistence.*;
import lombok.*;
import za.co.capitecbank.enums.Decision;

import java.time.Instant;

@Entity
@Table(schema = "fraud_service", name = "audit_log")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "log_id")
    private Long logId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transaction_id", nullable = false)
    private Transaction transaction;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "result_id", nullable = false)
    private FraudResult fraudResult;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_taken", length = 10, nullable = false)
    private Decision actionTaken;

    @Column(name = "notification_sent", nullable = false)
    private boolean notificationSent;

    @Column(name = "logged_at", nullable = false)
    private Instant loggedAt;

    @PrePersist
    void prePersist() {
        loggedAt = Instant.now();
    }
}
