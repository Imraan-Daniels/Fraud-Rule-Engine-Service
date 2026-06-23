package za.co.capitecbank.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalTime;

@Entity
@Table(schema = "fraud_service", name = "category_rules")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CategoryRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "rule_id")
    private Integer ruleId;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", nullable = false, unique = true)
    private Category category;

    @Column(name = "amount_limit", nullable = false, precision = 15, scale = 2)
    private BigDecimal amountLimit;

    @Column(name = "amount_points", nullable = false)
    private Integer amountPoints;

    @Column(name = "freq_limit", nullable = false)
    private Integer freqLimit;

    @Column(name = "freq_points", nullable = false)
    private Integer freqPoints;

    @Column(name = "velocity_limit", nullable = false)
    private Integer velocityLimit;

    @Column(name = "velocity_window_minutes", nullable = false)
    private Integer velocityWindowMinutes;

    @Column(name = "velocity_points", nullable = false)
    private Integer velocityPoints;

    @Column(name = "time_start", nullable = false)
    private LocalTime timeStart;

    @Column(name = "time_end", nullable = false)
    private LocalTime timeEnd;

    @Column(name = "time_points", nullable = false)
    private Integer timePoints;
}
