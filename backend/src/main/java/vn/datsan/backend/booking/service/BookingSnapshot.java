package vn.datsan.backend.booking.service;

import java.time.Instant;
import java.util.UUID;

import vn.datsan.backend.booking.entity.BookingStatus;
import vn.datsan.backend.booking.entity.BookingType;

/**
 * Ảnh chụp chỉ đọc của một đơn kèm sân, địa điểm và tổng hóa đơn, để các module khác
 * (payment, notification) dùng mà không giữ entity của module booking.
 *
 * @param totalAmount tổng hóa đơn (VND); null nếu đơn chưa có hóa đơn
 */
public record BookingSnapshot(
        UUID id,
        String bookingCode,
        BookingType bookingType,
        BookingStatus status,
        UUID memberAccountId,
        UUID courtId,
        String courtName,
        UUID venueId,
        String venueName,
        UUID ownerAccountId,
        Instant startsAt,
        Instant endsAt,
        Instant holdExpiresAt,
        Instant graceExpiresAt,
        Instant paidAt,
        Instant approvalDeadline,
        Long totalAmount
) {

    public boolean isMemberBooking() {
        return bookingType == BookingType.MEMBER_BOOKING;
    }

    public boolean isGuestBooking() {
        return bookingType == BookingType.OWNER_GUEST_BOOKING;
    }

    /** Đơn còn HOLD và chưa quá 5 phút giữ chỗ, kể cả khi tác vụ A1 chưa chạy. */
    public boolean isHoldOpen(Instant now) {
        return status == BookingStatus.HOLD && holdExpiresAt != null && now.isBefore(holdExpiresAt);
    }

    /** Còn nhận được tiền: HOLD/PAYMENT_GRACE và chưa quá hạn đối soát (Q05). */
    public boolean acceptsPayment(Instant now) {
        return (status == BookingStatus.HOLD || status == BookingStatus.PAYMENT_GRACE)
            && graceExpiresAt != null
            && now.isBefore(graceExpiresAt);
    }
}
