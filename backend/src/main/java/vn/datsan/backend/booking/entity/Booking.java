package vn.datsan.backend.booking.entity;

import java.time.Duration;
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

    /** Giữ chỗ 5 phút kể từ lúc tạo đơn thành viên. */
    public static final Duration HOLD_DURATION = Duration.ofMinutes(5);
    /** Sau giữ chỗ còn 90 giây chờ đối soát giao dịch cũ, không phát mã QR mới. */
    public static final Duration PAYMENT_GRACE_DURATION = Duration.ofSeconds(90);
    /** approvalDeadline = min(paidAt + 24h, startAt − 2h). */
    public static final Duration APPROVAL_WINDOW = Duration.ofHours(24);
    public static final Duration APPROVAL_CUTOFF_BEFORE_START = Duration.ofHours(2);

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

    /** Hạn giữ chỗ; null với đơn đặt hộ Guest. */
    public Instant holdExpiresAt() {
        return holdExpiry(bookingType, holdStartedAt, createdAt);
    }

    /** Hạn chờ đối soát; null với đơn đặt hộ Guest. */
    public Instant graceExpiresAt() {
        return graceExpiry(graceDeadline, holdExpiresAt());
    }

    public static Instant holdExpiry(BookingType type, Instant holdStartedAt, Instant createdAt) {
        if (type != BookingType.MEMBER_BOOKING) {
            return null;
        }
        return (holdStartedAt != null ? holdStartedAt : createdAt).plus(HOLD_DURATION);
    }

    public static Instant graceExpiry(Instant graceDeadline, Instant holdExpiresAt) {
        if (graceDeadline != null) {
            return graceDeadline;
        }
        return holdExpiresAt == null ? null : holdExpiresAt.plus(PAYMENT_GRACE_DURATION);
    }

    /**
     * T05/T08: cổng thanh toán xác nhận đủ tiền khi đơn còn HOLD hoặc PAYMENT_GRACE.
     * Bên gọi đã khóa đơn và kiểm tra hạn đối soát.
     */
    public void markPaid(Instant paidAt) {
        if (bookingType != BookingType.MEMBER_BOOKING
                || (status != BookingStatus.HOLD && status != BookingStatus.PAYMENT_GRACE)) {
            throw new IllegalStateException("Booking " + id + " cannot be paid from " + status);
        }
        Instant byWindow = paidAt.plus(APPROVAL_WINDOW);
        Instant byStart = startsAt.minus(APPROVAL_CUTOFF_BEFORE_START);
        this.status = BookingStatus.PAID;
        this.paidAt = paidAt;
        this.approvalDeadline = byWindow.isBefore(byStart) ? byWindow : byStart;
    }

    /** T20: khoản hoàn của đơn thành viên đã được hai bên xác nhận. Không nhả lịch lần hai. */
    public void markRefunded() {
        if (status != BookingStatus.CANCELLED) {
            throw new IllegalStateException("Booking " + id + " cannot be refunded from " + status);
        }
        this.status = BookingStatus.REFUNDED;
    }
}
