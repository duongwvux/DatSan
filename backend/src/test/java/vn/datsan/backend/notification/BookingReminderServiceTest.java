package vn.datsan.backend.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.datsan.backend.payment.PaymentFixture.code;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import vn.datsan.backend.notification.service.BookingReminderService;
import vn.datsan.backend.payment.PaymentFixture;

/** Tác vụ A5, A6: chạy lặp vẫn chỉ nhắc một lần, chỉ nhắc đơn trong cửa sổ thời gian. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class BookingReminderServiceTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired BookingReminderService reminders;
    @Autowired EntityManager em;

    PaymentFixture data;
    PaymentFixture.Place place;
    UUID member;
    Instant now;

    @BeforeEach
    void setUp() {
        data = new PaymentFixture(jdbc);
        place = data.place("Chủ sân nhắc lịch");
        member = data.user("Thành viên nhắc lịch", "MEMBER");
        now = Instant.now();
    }

    @Test
    void remindsMembersTwoHoursBeforePlayOnlyOnce() {
        UUID soon = confirmed(now.plus(Duration.ofMinutes(90)));
        UUID later = confirmed(now.plus(Duration.ofHours(3)));

        assertThat(reminders.remindUpcomingBookings(now)).isGreaterThanOrEqualTo(1);
        assertThat(reminded(soon, "START_SOON")).isTrue();
        assertThat(reminded(later, "START_SOON")).isFalse();

        assertThat(reminders.remindUpcomingBookings(now.plusSeconds(300))).isZero();
    }

    @Test
    void remindsOwnersOnceToRecordResultsWithinTheResultWindow() {
        UUID justEnded = confirmed(now.minus(Duration.ofHours(2)));
        UUID longAgo = confirmed(now.minus(Duration.ofHours(27)));
        UUID recorded = confirmed(now.minus(Duration.ofHours(2)));
        jdbc.update("update bookings set result_recorded_at = now() where id = ?", recorded);

        assertThat(reminders.remindPendingResults(now)).isGreaterThanOrEqualTo(1);
        assertThat(reminders.remindPendingResults(now)).isZero();

        assertThat(reminded(justEnded, "RESULT_PENDING")).isTrue();
        assertThat(reminded(longAgo, "RESULT_PENDING")).isFalse();
        assertThat(reminded(recorded, "RESULT_PENDING")).isFalse();
        em.flush();
        assertThat(data.count("""
            select count(*) from notifications
            where recipient_account_id = ? and booking_id = ? and notification_type = 'BOOKING_RESULT_REMINDER'
            """, place.ownerId(), justEnded)).isEqualTo(1);
    }

    /** Đơn đã xác nhận, dài 1 giờ, bắt đầu lúc {@code start}. */
    private UUID confirmed(Instant start) {
        return data.booking(place, member, code(), "CONFIRMED", now.minus(Duration.ofDays(3)), start, start.plusSeconds(3600));
    }

    /** Đọc bằng SQL trong cùng transaction của test nên phải đẩy các thay đổi JPA xuống trước. */
    private boolean reminded(UUID booking, String type) {
        em.flush();
        return data.count("select count(*) from booking_reminders where booking_id = ? and reminder_type = ?",
            booking, type) == 1;
    }
}
