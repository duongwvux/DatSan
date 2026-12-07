package vn.datsan.backend.notification.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.booking.event.BookingStatusChanged;

/**
 * Chỉ chạy khi bước chuyển trạng thái đã commit. Lỗi gửi thông báo được nuốt lại để không
 * làm request nghiệp vụ (đã thành công) trả lỗi.
 */
@Component
@RequiredArgsConstructor
public class BookingNotificationListener {
    private static final Logger log = LoggerFactory.getLogger(BookingNotificationListener.class);

    private final BookingNotificationService handler;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onStatusChanged(BookingStatusChanged event) {
        try {
            handler.onStatusChanged(event);
        } catch (RuntimeException ex) {
            log.error(
                "Failed to notify booking status change: bookingId={}, to={}",
                event.bookingId(),
                event.toStatus(),
                ex
            );
        }
    }
}
