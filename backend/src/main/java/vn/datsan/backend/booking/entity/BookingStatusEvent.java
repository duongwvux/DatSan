package vn.datsan.backend.booking.entity;

import java.time.Instant;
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

/** Một dòng lịch sử chuyển trạng thái đơn, ghi cùng transaction với việc đổi bookings.status. */
@Entity
@Table(name = "booking_status_events")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BookingStatusEvent {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID bookingId;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "booking_status")
    private BookingStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "booking_status")
    private BookingStatus toStatus;

    @Column(length = 50)
    private String reasonCode;

    @Column(columnDefinition = "text")
    private String note;

    /** Null khi hệ thống hoặc cổng thanh toán thực hiện. */
    private UUID changedByAccountId;

    @Column(nullable = false)
    private Instant changedAt;

    public BookingStatusEvent(
            UUID bookingId,
            BookingStatus fromStatus,
            BookingStatus toStatus,
            String reasonCode,
            String note,
            UUID changedByAccountId,
            Instant changedAt
    ) {
        this.id = UUID.randomUUID();
        this.bookingId = Objects.requireNonNull(bookingId, "bookingId");
        this.fromStatus = fromStatus;
        this.toStatus = Objects.requireNonNull(toStatus, "toStatus");
        this.reasonCode = reasonCode;
        this.note = note;
        this.changedByAccountId = changedByAccountId;
        this.changedAt = Objects.requireNonNull(changedAt, "changedAt");
    }
}
