package vn.datsan.backend.notification.service;

import static vn.datsan.backend.notification.service.MessageFormats.dateTime;
import static vn.datsan.backend.notification.service.MessageFormats.slot;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.booking.service.BookingPaymentService;
import vn.datsan.backend.booking.service.BookingSnapshot;
import vn.datsan.backend.notification.entity.BookingReminder;
import vn.datsan.backend.notification.entity.NotificationType;
import vn.datsan.backend.notification.repository.BookingReminderRepository;
import vn.datsan.backend.user.entity.User;
import vn.datsan.backend.user.service.UserAccountService;

/**
 * Tác vụ nhắc A5, A6 (use-case-api.md mục 3.4). Mỗi lời nhắc được đánh dấu trong
 * booking_reminders trước khi gửi, nên chạy lặp vẫn chỉ nhắc một lần.
 */
@Service
@RequiredArgsConstructor
public class BookingReminderService {
    /** A6: email nhắc lịch trước giờ chơi 2 giờ. */
    public static final Duration START_REMINDER_LEAD = Duration.ofHours(2);
    /** A5 và Q08: chủ sân chốt kết quả trong [endAt, endAt + 24h]. */
    public static final Duration RESULT_WINDOW = Duration.ofHours(24);

    private final BookingPaymentService bookings;
    private final BookingReminderRepository reminders;
    private final NotificationService notifications;
    private final UserAccountService users;
    private final MailService mail;

    /** A5: nhắc chủ sân chốt kết quả một lần cho đơn đã qua giờ kết thúc. Trả số lời nhắc đã gửi. */
    @Transactional
    public int remindPendingResults(Instant now) {
        int sent = 0;

        for (BookingSnapshot booking : bookings.findConfirmedBookingsEndedBetween(now.minus(RESULT_WINDOW), now)) {
            if (booking.ownerAccountId() == null || !markIfAbsent(booking.id(), BookingReminder.Type.RESULT_PENDING, now)) {
                continue;
            }

            notifications.notify(
                booking.ownerAccountId(),
                NotificationType.BOOKING_RESULT_REMINDER,
                "Nhắc chốt kết quả",
                "Đơn " + booking.bookingCode() + " (" + booking.courtName() + ", "
                    + slot(booking.startsAt(), booking.endsAt()) + ") đã kết thúc. Hãy chốt khách đến hay vắng trước "
                    + dateTime(booking.endsAt().plus(RESULT_WINDOW)) + ".",
                "/owner/bookings",
                booking.id()
            );
            sent++;
        }

        return sent;
    }

    /** A6: email nhắc thành viên trước giờ chơi 2 giờ, mỗi đơn một lần. Trả số email đã gửi. */
    @Transactional
    public int remindUpcomingBookings(Instant now) {
        int sent = 0;

        for (BookingSnapshot booking : bookings.findConfirmedMemberBookingsStartingBetween(now, now.plus(START_REMINDER_LEAD))) {
            String email = booking.memberAccountId() == null ? null :
                users.findById(booking.memberAccountId()).map(User::getEmail).orElse(null);

            if (email == null || !markIfAbsent(booking.id(), BookingReminder.Type.START_SOON, now)) {
                continue;
            }

            mail.send(email, "Nhắc lịch chơi lúc " + dateTime(booking.startsAt()), """
                Bạn có lịch chơi sắp tới:

                Đơn: %s
                Sân: %s – %s
                Thời gian: %s

                Chúc bạn có buổi chơi vui vẻ.
                """.formatted(
                    booking.bookingCode(),
                    booking.venueName(),
                    booking.courtName(),
                    slot(booking.startsAt(), booking.endsAt())
                ));
            sent++;
        }

        return sent;
    }

    private boolean markIfAbsent(UUID bookingId, BookingReminder.Type type, Instant now) {
        if (reminders.existsById(new BookingReminder.Key(bookingId, type))) {
            return false;
        }
        reminders.save(new BookingReminder(bookingId, type, now));
        return true;
    }
}
