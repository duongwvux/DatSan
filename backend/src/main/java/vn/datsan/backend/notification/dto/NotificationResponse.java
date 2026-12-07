package vn.datsan.backend.notification.dto;

import java.time.Instant;
import java.util.UUID;

import vn.datsan.backend.notification.entity.Notification;
import vn.datsan.backend.notification.entity.NotificationType;

/** Khớp {@code AppNotification} của frontend. */
public record NotificationResponse(
        UUID id,
        NotificationType type,
        String title,
        String body,
        String link,
        boolean read,
        Instant createdAt
) {

    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(
            notification.getId(),
            notification.getType(),
            notification.getTitle(),
            notification.getContent(),
            notification.getLink(),
            notification.isRead(),
            notification.getCreatedAt()
        );
    }
}
