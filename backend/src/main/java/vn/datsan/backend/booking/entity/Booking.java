package vn.datsan.backend.booking.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import vn.datsan.backend.venue.entity.Court;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "bookings")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Booking {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 50)
    private String bookingCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "court_id", nullable = false)
    private Court court;

    private UUID discountCodeId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private BookingType bookingType;

    private UUID memberAccountId;

    @Column(nullable = false)
    private UUID createdByAccountId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "booking_status")
    private BookingStatus status;

    @Column(nullable = false)
    private Instant startsAt;

    @Column(nullable = false)
    private Instant endsAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant holdStartedAt;
    private Instant graceDeadline;
    private Instant paidAt;
    private Instant approvalDeadline;
    private Instant confirmedAt;
    private Instant cancelledAt;
    private Instant resultRecordedAt;
    private Boolean guestAttended;

    @Column(columnDefinition = "text")
    private String note;

    @Column(columnDefinition = "text")
    private String cancellationReason;

    public Booking(String bookingCode, Court court, BookingType bookingType, UUID createdByAccountId,
                   Instant startsAt, Instant endsAt, Instant createdAt) {
        if (!endsAt.isAfter(startsAt)) {
            throw new IllegalArgumentException("endsAt must be after startsAt");
        }
        this.id = UUID.randomUUID();
        this.bookingCode = bookingCode;
        this.court = court;
        this.bookingType = java.util.Objects.requireNonNull(bookingType);
        this.createdByAccountId = createdByAccountId;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.createdAt = createdAt;
        if (bookingType == BookingType.MEMBER_BOOKING) {
            this.memberAccountId = createdByAccountId;
            this.status = BookingStatus.HOLD;
            this.holdStartedAt = createdAt;
        } else {
            this.status = BookingStatus.CONFIRMED;
            this.confirmedAt = createdAt;
        }
    }
}
