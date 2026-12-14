package vn.datsan.backend.notification.event;

import java.util.UUID;

import vn.datsan.backend.notification.dto.NotificationResponse;

/**
 * Phát khi có thông báo mới, trong transaction tạo thông báo. {@code realtime.NotificationPublisher}
 * nghe sau khi commit và đẩy {@code {eventId, notification}} tới {@code /user/queue/notifications}
 * của {@code recipientAccountId}.
 */
public record NotificationCreated(
        UUID eventId,
        UUID recipientAccountId,
        NotificationResponse notification
) {
}
