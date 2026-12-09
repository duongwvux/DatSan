package vn.datsan.backend.venue.entity;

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
@Table(name = "blacklist_entries")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BlacklistEntry {

    @Id
    private UUID id;

    @Column(name = "venue_id", nullable = false)
    private UUID venueId;

    @Column(name = "member_account_id", nullable = false)
    private UUID memberAccountId;

    @Column(name = "related_booking_id")
    private UUID relatedBookingId;

    @Column(name = "related_booking_code", length = 50)
    private String relatedBookingCode;

    @Column(name = "debt_amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal debtAmount;

    @Column(nullable = false, columnDefinition = "text")
    private String reason;

    @Column(name = "blocked_at", nullable = false, updatable = false)
    private Instant blockedAt;

    @Column(name = "unblocked_at")
    private Instant unblockedAt;

    public BlacklistEntry(
            UUID venueId,
            UUID memberAccountId,
            UUID relatedBookingId,
            String relatedBookingCode,
            long debtAmount,
            String reason,
            Instant blockedAt
    ) {
        this.id = UUID.randomUUID();
        this.venueId = Objects.requireNonNull(venueId);
        this.memberAccountId = Objects.requireNonNull(memberAccountId);
        this.relatedBookingId = relatedBookingId;
        this.relatedBookingCode = relatedBookingCode;
        this.debtAmount = BigDecimal.valueOf(debtAmount);
        this.reason = Objects.requireNonNull(reason);
        this.blockedAt = Objects.requireNonNull(blockedAt);
    }

    public boolean isRemoved() {
        return unblockedAt != null;
    }

    public void remove(Instant now) {
        if (this.unblockedAt == null) {
            this.unblockedAt = Objects.requireNonNull(now);
        }
    }

    public long debtAmountVnd() {
        return debtAmount.longValueExact();
    }
}
