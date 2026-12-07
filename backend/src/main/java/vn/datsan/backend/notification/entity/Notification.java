package vn.datsan.backend.notification.entity;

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

@Entity
@Table(name = "notifications")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Notification {
    public static final int TITLE_MAX = 200;
    public static final int CONTENT_MAX = 2000;

    @Id
    private UUID id;

    @Column(name = "recipient_account_id", nullable = false)
    private UUID recipientAccountId;

    private UUID bookingId;

    @Enumerated(EnumType.STRING)
    @Column(name = "notification_type", nullable = false, length = 40)
    private NotificationType type;

    @Column(nullable = false, length = TITLE_MAX)
    private String title;

    /** Nội dung hiển thị; API trả ra dưới tên {@code body}. */
    @Column(nullable = false, length = CONTENT_MAX)
    private String content;

    @Column(length = 500)
    private String link;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant readAt;

    public Notification(
            UUID recipientAccountId,
            NotificationType type,
            String title,
            String content,
            String link,
            UUID bookingId,
            Instant createdAt
    ) {
        this.id = UUID.randomUUID();
        this.recipientAccountId = Objects.requireNonNull(recipientAccountId, "recipientAccountId");
        this.type = Objects.requireNonNull(type, "type");
        this.title = truncate(Objects.requireNonNull(title, "title"), TITLE_MAX);
        this.content = truncate(Objects.requireNonNull(content, "content"), CONTENT_MAX);
        this.link = link;
        this.bookingId = bookingId;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
    }

    public boolean isRead() {
        return readAt != null;
    }

    /** Đánh dấu đã đọc; gọi lại không đổi thời điểm đọc đầu tiên. */
    public void markRead(Instant now) {
        if (readAt == null) {
            this.readAt = Objects.requireNonNull(now, "now");
        }
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max - 1) + "…";
    }
}
