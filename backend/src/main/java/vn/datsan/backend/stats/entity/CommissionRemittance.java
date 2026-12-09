package vn.datsan.backend.stats.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "commission_remittances")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CommissionRemittance {

    @Id
    private UUID id;

    @Column(name = "statement_id", nullable = false, unique = true)
    private UUID statementId;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;

    @Column(name = "transferred_at", nullable = false)
    private Instant transferredAt;

    @Column(name = "reference_code", nullable = false, length = 150)
    private String referenceCode;

    @Column(name = "proof_file_id")
    private UUID proofFileId;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    public CommissionRemittance(
            UUID statementId,
            long amount,
            Instant transferredAt,
            String referenceCode,
            UUID proofFileId
    ) {
        this.id = UUID.randomUUID();
        this.statementId = Objects.requireNonNull(statementId);
        this.amount = BigDecimal.valueOf(amount);
        this.transferredAt = Objects.requireNonNull(transferredAt);
        this.referenceCode = Objects.requireNonNull(referenceCode);
        this.proofFileId = proofFileId;
    }

    public long amountVnd() {
        return amount.longValueExact();
    }
}
