package vn.datsan.backend.stats.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "commission_statements")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CommissionStatement {

    @Id
    private UUID id;

    @Column(name = "venue_id", nullable = false)
    private UUID venueId;

    @Column(name = "period_month", nullable = false)
    private LocalDate periodMonth;

    @Column(name = "total_received", nullable = false, precision = 18, scale = 2)
    private BigDecimal totalReceived;

    @Column(name = "commission_rate", nullable = false, precision = 5, scale = 4)
    private BigDecimal commissionRate;

    @Column(name = "commission_amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal commissionAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CommissionStatementStatus status;

    @Column(name = "issued_at", nullable = false)
    private Instant issuedAt;

    @Column(name = "due_at", nullable = false)
    private Instant dueAt;

    public CommissionStatement(
            UUID venueId,
            LocalDate periodMonth,
            long totalReceived,
            BigDecimal commissionRate,
            long commissionAmount,
            Instant issuedAt,
            Instant dueAt
    ) {
        this.id = UUID.randomUUID();
        this.venueId = Objects.requireNonNull(venueId);
        this.periodMonth = Objects.requireNonNull(periodMonth);
        this.totalReceived = BigDecimal.valueOf(totalReceived);
        this.commissionRate = Objects.requireNonNull(commissionRate);
        this.commissionAmount = BigDecimal.valueOf(commissionAmount);
        this.status = CommissionStatementStatus.ISSUED;
        this.issuedAt = Objects.requireNonNull(issuedAt);
        this.dueAt = Objects.requireNonNull(dueAt);
    }

    public long totalReceivedVnd() {
        return totalReceived.longValueExact();
    }

    public long commissionAmountVnd() {
        return commissionAmount.longValueExact();
    }

    public void markRemitted() {
        this.status = CommissionStatementStatus.REMITTED;
    }
}
