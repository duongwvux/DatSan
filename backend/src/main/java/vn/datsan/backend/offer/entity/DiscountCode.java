package vn.datsan.backend.offer.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Mã giảm giá một lần của địa điểm (UC-14). Chỉ mã {@link ContentStatus#APPROVED} còn hạn mới được
 * {@code PricingService} áp dụng; khoảng hiệu lực là [validFrom, validUntil).
 */
@Entity
@Table(name = "discount_codes")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DiscountCode {

    @Id
    private UUID id;

    @Column(name = "venue_id", nullable = false, updatable = false)
    private UUID venueId;

    @Column(nullable = false, unique = true, length = 60, updatable = false)
    private String code;

    @Column(name = "discount_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal discountPercent;

    @Column(name = "valid_from", nullable = false)
    private Instant validFrom;

    @Column(name = "valid_until", nullable = false)
    private Instant validUntil;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status", nullable = false, length = 30)
    private ContentStatus status;

    @Column(name = "rejection_reason", columnDefinition = "text")
    private String rejectionReason;

    @Column(name = "reviewed_by_account_id")
    private UUID reviewedByAccountId;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "discount_code_courts", joinColumns = @JoinColumn(name = "discount_code_id"))
    @Column(name = "court_id", nullable = false)
    private Set<UUID> courtIds = new LinkedHashSet<>();

    public DiscountCode(
            UUID venueId,
            String code,
            BigDecimal discountPercent,
            Instant validFrom,
            Instant validUntil,
            Set<UUID> courtIds,
            Instant now
    ) {
        this.id = UUID.randomUUID();
        this.venueId = Objects.requireNonNull(venueId);
        this.code = Objects.requireNonNull(code);
        this.discountPercent = Objects.requireNonNull(discountPercent);
        this.validFrom = Objects.requireNonNull(validFrom);
        this.validUntil = Objects.requireNonNull(validUntil);
        this.courtIds.addAll(courtIds);
        this.status = ContentStatus.PENDING;
        this.createdAt = Objects.requireNonNull(now);
    }

    public Set<UUID> getCourtIds() {
        return Collections.unmodifiableSet(courtIds);
    }

    public void approve(UUID adminId, Instant now) {
        requirePending();
        this.status = ContentStatus.APPROVED;
        this.reviewedByAccountId = Objects.requireNonNull(adminId);
        this.reviewedAt = Objects.requireNonNull(now);
    }

    public void reject(UUID adminId, String reason, Instant now) {
        requirePending();
        this.status = ContentStatus.REJECTED;
        this.rejectionReason = Objects.requireNonNull(reason);
        this.reviewedByAccountId = Objects.requireNonNull(adminId);
        this.reviewedAt = Objects.requireNonNull(now);
    }

    private void requirePending() {
        if (status != ContentStatus.PENDING) {
            throw new IllegalStateException("Discount code " + id + " is already decided");
        }
    }
}
