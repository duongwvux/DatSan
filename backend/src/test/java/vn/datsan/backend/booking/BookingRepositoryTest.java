package vn.datsan.backend.booking;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import vn.datsan.backend.booking.entity.Booking;
import vn.datsan.backend.booking.entity.BookingType;
import vn.datsan.backend.booking.repository.BookingRepository;
import vn.datsan.backend.user.entity.User;
import vn.datsan.backend.user.repository.UserRepository;
import vn.datsan.backend.venue.entity.Court;
import vn.datsan.backend.venue.repository.CourtRepository;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class BookingRepositoryTest {

    @Autowired CourtRepository courts;
    @Autowired BookingRepository bookings;
    @Autowired UserRepository users;
    @Autowired EntityManager entities;
    @Autowired JdbcTemplate jdbc;

    @Test
    void findsOnlyOccupyingBookingsOnRequestedCourtWithinHalfOpenWindow() {
        Instant now = Instant.parse("2026-12-01T00:00:00Z");
        UUID venue = UUID.randomUUID();
        UUID sport = UUID.randomUUID();
        UUID user = users.saveAndFlush(new User("Player", "court@example.org", "court@example.org", null, now)).getId();
        jdbc.update("insert into sports (id, name) values (?, ?)", sport, "Test sport");
        jdbc.update("""
                insert into venues (id, owner_account_id, name, address, status, created_at)
                values (?, ?, 'Test venue', 'Test address', 'ACTIVE', current_timestamp)
                """, venue, user);
        Court court = courts.save(new Court(venue, sport, "A", null, now));
        Court other = courts.save(new Court(venue, sport, "B", null, now));
        Instant start = now.plus(1, ChronoUnit.DAYS);
        Instant end = start.plus(10, ChronoUnit.HOURS);
        Instant bookingStart = start;
        for (String status : new String[]{"HOLD", "PAYMENT_GRACE", "PAID", "CONFIRMED", "CANCELLED",
                "REFUNDED", "EXPIRED", "NO_SHOW", "COMPLETED"}) {
            Booking booking = bookings.saveAndFlush(new Booking(status, court, BookingType.MEMBER_BOOKING,
                    user, bookingStart, bookingStart.plusSeconds(3600), now));
            jdbc.update("update bookings set status = ? where id = ?", status, booking.getId());
            bookingStart = bookingStart.plusSeconds(3600);
        }
        bookings.save(new Booking("before", court, BookingType.MEMBER_BOOKING, user,
                start.minusSeconds(3600), start, now));
        bookings.save(new Booking("after", court, BookingType.MEMBER_BOOKING, user, end, end.plusSeconds(3600), now));
        bookings.save(new Booking("other", other, BookingType.OWNER_GUEST_BOOKING, user, start, end, now));
        entities.flush();
        entities.clear();

        assertThat(courts.findByVenueIdOrderByCourtNameAsc(venue)).extracting(Court::getCourtName)
                .containsExactly("A", "B");
        assertThat(bookings.findOccupyingBookings(court.getId(), start, end)).extracting(Booking::getBookingCode)
                .containsExactlyInAnyOrder("HOLD", "PAYMENT_GRACE", "PAID", "CONFIRMED");
        assertThat(bookings.findOccupyingBookings(court.getId(), start.plusSeconds(1800), start.plusSeconds(5400)))
                .extracting(Booking::getBookingCode).containsExactly("HOLD", "PAYMENT_GRACE");
    }
}
