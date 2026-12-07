package vn.datsan.backend.notification.service;

import static vn.datsan.backend.notification.service.MessageFormats.dateTime;
import static vn.datsan.backend.notification.service.MessageFormats.slot;
import static vn.datsan.backend.notification.service.MessageFormats.vnd;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.booking.entity.BookingStatus;
import vn.datsan.backend.booking.event.BookingStatusChanged;
import vn.datsan.backend.booking.service.BookingPaymentService;
import vn.datsan.backend.booking.service.BookingSnapshot;
import vn.datsan.backend.notification.entity.NotificationType;
import vn.datsan.backend.user.entity.User;
import vn.datsan.backend.user.service.UserAccountService;

/**
 * Thông báo và email theo bước chuyển trạng thái đơn (F40–F42), chạy sau khi bước chuyển đã
 * commit. Nhờ vậy TV2 chỉ cần phát {@link BookingStatusChanged}, không phải tự soạn thông báo.
 *
 * <p>Thông báo trong ứng dụng khi thanh toán thành công và khi phát sinh hoàn tiền do module
 * payment tạo ngay trong transaction (cần số tiền, hạn hoàn); ở đây chỉ gửi phần còn lại.
 */
@Service
@RequiredArgsConstructor
public class BookingNotificationService {
    private final BookingPaymentService bookings;
    private final NotificationService notifications;
    private final UserAccountService users;
    private final MailService mail;

    /** Transaction mới: transaction của bước chuyển đã commit xong. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onStatusChanged(BookingStatusChanged event) {
        Optional<BookingSnapshot> found = bookings.find(event.bookingId());

        if (found.isEmpty() || !found.get().isMemberBooking() || found.get().memberAccountId() == null) {
            // Đơn đặt hộ Guest không có tài khoản thành viên để báo.
            return;
        }

        BookingSnapshot booking = found.get();

        switch (event.toStatus()) {
            case PAID -> emailPaymentReceived(booking);
            case CONFIRMED -> onConfirmed(booking);
            case CANCELLED -> onCancelled(booking, event);
            case EXPIRED -> onExpired(booking);
            default -> {
                // COMPLETED, NO_SHOW, REFUNDED: không gửi thêm.
            }
        }
    }

    private void onConfirmed(BookingSnapshot booking) {
        String where = where(booking);

        notifications.notify(
            booking.memberAccountId(),
            NotificationType.BOOKING_CONFIRMED,
            "Đặt sân thành công",
            "Chủ sân đã xác nhận đơn " + booking.bookingCode() + ": " + where + ".",
            memberLink(booking),
            booking.id()
        );
        email(booking, "Đặt sân thành công – đơn " + booking.bookingCode(), """
            Chủ sân đã xác nhận đơn %s.

            Sân: %s
            Tổng tiền đã thanh toán: %s

            Hẹn gặp bạn ở sân. Hệ thống sẽ gửi email nhắc trước giờ chơi 2 giờ.
            """.formatted(booking.bookingCode(), where, money(booking)));
    }

    private void onCancelled(BookingSnapshot booking, BookingStatusChanged event) {
        // Hủy khi chưa thanh toán: chính thành viên thao tác, không phát sinh tiền, không báo thêm.
        if (event.fromStatus() == BookingStatus.HOLD || event.fromStatus() == BookingStatus.PAYMENT_GRACE) {
            return;
        }

        email(booking, "Đơn " + booking.bookingCode() + " đã bị hủy", """
            Đơn %s (%s) đã bị hủy%s.

            Số tiền bạn đã thanh toán (%s) sẽ được chủ sân hoàn lại 100%%. Khi nhận được tiền, hãy mở
            chi tiết đơn trên DatSan và bấm xác nhận đã nhận tiền.
            """.formatted(booking.bookingCode(), where(booking), reasonText(event.reasonCode()), money(booking)));
    }

    private void onExpired(BookingSnapshot booking) {
        notifications.notify(
            booking.memberAccountId(),
            NotificationType.BOOKING_EXPIRED,
            "Đơn đã hết hạn giữ chỗ",
            "Đơn " + booking.bookingCode() + " chưa được thanh toán kịp nên đã hết hạn, khung giờ đã được mở lại.",
            memberLink(booking),
            booking.id()
        );
    }

    private void emailPaymentReceived(BookingSnapshot booking) {
        String deadline = booking.approvalDeadline() == null ? "" :
            "\nChủ sân sẽ xác nhận trước " + dateTime(booking.approvalDeadline())
                + "; quá hạn đơn tự hủy và bạn được hoàn 100%.";

        email(booking, "Đã nhận thanh toán – đơn " + booking.bookingCode(), """
            DatSan đã nhận %s cho đơn %s.

            Sân: %s%s
            """.formatted(money(booking), booking.bookingCode(), where(booking), deadline));
    }

    private void email(BookingSnapshot booking, String subject, String body) {
        users.findById(booking.memberAccountId())
            .map(User::getEmail)
            .ifPresent(to -> mail.send(to, subject, body));
    }

    private static String where(BookingSnapshot booking) {
        return booking.venueName() + " – " + booking.courtName() + ", " + slot(booking.startsAt(), booking.endsAt());
    }

    private static String money(BookingSnapshot booking) {
        return booking.totalAmount() == null ? "—" : vnd(booking.totalAmount());
    }

    private static String memberLink(BookingSnapshot booking) {
        return "/me/bookings/" + booking.id();
    }

    private static String reasonText(String reasonCode) {
        if (reasonCode == null) {
            return "";
        }
        return switch (reasonCode) {
            case "MEMBER_CANCELLED" -> " theo yêu cầu của bạn";
            case "OWNER_REJECTED" -> " do chủ sân từ chối";
            case "OWNER_CANCELLED" -> " do chủ sân hủy";
            case "APPROVAL_TIMEOUT" -> " do chủ sân không xác nhận kịp hạn";
            default -> "";
        };
    }
}
