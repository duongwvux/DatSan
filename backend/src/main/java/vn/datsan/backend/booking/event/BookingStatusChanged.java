package vn.datsan.backend.booking.event;

import java.time.Instant;
import java.util.UUID;

import vn.datsan.backend.booking.entity.BookingStatus;
import vn.datsan.backend.booking.entity.BookingType;

/**
 * Phát mỗi khi đơn đổi trạng thái, trong transaction của bước chuyển. Bên nghe dùng
 * {@code @TransactionalEventListener(phase = AFTER_COMMIT)} để chỉ chạy khi đã commit:
 * module notification gửi thông báo/email, module realtime (TV2) đẩy lên WebSocket.
 *
 * @param eventId    để client loại sự kiện trùng (mục 5.2)
 * @param reasonCode lý do theo mã nghiệp vụ, ví dụ PAYMENT_RECEIVED, MEMBER_CANCELLED, OWNER_REJECTED
 * @param actorAccountId null khi hệ thống hoặc cổng thanh toán thực hiện
 */
public record BookingStatusChanged(
        UUID eventId,
        UUID bookingId,
        String bookingCode,
        BookingType bookingType,
        UUID courtId,
        UUID memberAccountId,
        BookingStatus fromStatus,
        BookingStatus toStatus,
        String reasonCode,
        UUID actorAccountId,
        Instant startsAt,
        Instant endsAt,
        Instant occurredAt
) {
}
