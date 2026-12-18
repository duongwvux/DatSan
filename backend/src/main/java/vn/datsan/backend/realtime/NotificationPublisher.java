package vn.datsan.backend.realtime;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.notification.event.NotificationCreated;

/**
 * F41: đẩy thông báo mới tới chuông của người nhận ({@code /user/queue/notifications}) sau khi
 * transaction tạo thông báo commit; transaction rollback thì không gửi gì. Lỗi đẩy chỉ ghi log:
 * thông báo đã lưu, chuông vẫn tự tải lại định kỳ.
 */
@Component
@RequiredArgsConstructor
public class NotificationPublisher {
    private static final Logger log = LoggerFactory.getLogger(NotificationPublisher.class);

    private final SimpMessagingTemplate messaging;

    @TransactionalEventListener
    public void afterCommit(NotificationCreated event) {
        try {
            messaging.convertAndSendToUser(
                event.recipientAccountId().toString(),
                "/queue/notifications",
                Map.of("eventId", event.eventId(), "notification", event.notification())
            );
        } catch (MessagingException ex) {
            log.warn("Failed to push notification {}", event.notification().id(), ex);
        }
    }
}
