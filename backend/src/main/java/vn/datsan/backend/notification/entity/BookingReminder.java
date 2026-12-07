package vn.datsan.backend.notification.entity;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Đánh dấu một lời nhắc đã gửi cho đơn, để tác vụ chạy lặp chỉ nhắc một lần. */
@Entity
@Table(name = "booking_reminders")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BookingReminder {

    public enum Type {
        /** A6: email nhắc lịch trước giờ chơi 2 giờ. */
        START_SOON,
        /** A5: nhắc chủ sân chốt kết quả sau giờ kết thúc. */
        RESULT_PENDING
    }

    @Embeddable
    public record Key(
            @Column(name = "booking_id", nullable = false) UUID bookingId,
            @Enumerated(EnumType.STRING)
            @Column(name = "reminder_type", nullable = false, length = 30) Type type
    ) implements Serializable {
    }

    @EmbeddedId
    private Key key;

    @Column(nullable = false)
    private Instant sentAt;

    public BookingReminder(UUID bookingId, Type type, Instant sentAt) {
        this.key = new Key(bookingId, type);
        this.sentAt = sentAt;
    }
}
