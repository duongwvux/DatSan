package vn.datsan.backend.notification.service;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.common.exception.ResourceNotFoundException;
import vn.datsan.backend.common.web.PageResponse;
import vn.datsan.backend.notification.dto.NotificationPageResponse;
import vn.datsan.backend.notification.dto.NotificationResponse;
import vn.datsan.backend.notification.entity.Notification;
import vn.datsan.backend.notification.entity.NotificationType;
import vn.datsan.backend.notification.event.NotificationCreated;
import vn.datsan.backend.notification.repository.NotificationRepository;
import vn.datsan.backend.user.entity.Role;
import vn.datsan.backend.user.service.UserAccountService;

/**
 * Thông báo trong ứng dụng (F41, F42). Các module khác gọi {@link #notify} trong transaction
 * nghiệp vụ của mình: thông báo được lưu cùng lúc với thay đổi, còn việc đẩy realtime chạy sau
 * khi commit qua sự kiện {@link NotificationCreated}.
 */
@Service
@RequiredArgsConstructor
public class NotificationService {
    private final NotificationRepository notifications;
    private final UserAccountService users;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @Transactional
    public NotificationResponse notify(
            UUID recipientAccountId,
            NotificationType type,
            String title,
            String body,
            String link,
            UUID bookingId
    ) {
        Notification saved = notifications.save(new Notification(
            recipientAccountId, type, title, body, link, bookingId, clock.instant()));
        NotificationResponse response = NotificationResponse.from(saved);

        events.publishEvent(new NotificationCreated(UUID.randomUUID(), recipientAccountId, response));
        return response;
    }

    /** Gửi cho mọi quản trị viên đang hoạt động, ví dụ khi khoản hoàn tiền quá hạn (A4). */
    @Transactional
    public int notifyAdmins(NotificationType type, String title, String body, String link, UUID bookingId) {
        List<UUID> admins = users.findActiveIdsByRole(Role.ADMIN);

        admins.forEach(admin -> notify(admin, type, title, body, link, bookingId));
        return admins.size();
    }

    @Transactional(readOnly = true)
    public NotificationPageResponse list(UUID recipientAccountId, Pageable pageable) {
        PageResponse<NotificationResponse> page = PageResponse.of(
            notifications.findByRecipientAccountId(recipientAccountId, pageable),
            NotificationResponse::from
        );

        return NotificationPageResponse.of(
            page, notifications.countByRecipientAccountIdAndReadAtIsNull(recipientAccountId));
    }

    /** Thông báo của người khác trả 404 như không tồn tại. */
    @Transactional
    public NotificationResponse markRead(UUID recipientAccountId, UUID notificationId) {
        Notification notification = notifications
            .findByIdAndRecipientAccountId(notificationId, recipientAccountId)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông báo."));

        notification.markRead(clock.instant());
        return NotificationResponse.from(notification);
    }
}
