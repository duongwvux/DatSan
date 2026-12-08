package vn.datsan.backend.booking.service;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import vn.datsan.backend.booking.entity.BookingStatus;
import vn.datsan.backend.booking.event.BookingStatusChanged;

@Component
@RequiredArgsConstructor
class BookingStateChanges {
    private final JdbcTemplate jdbc;
    private final ApplicationEventPublisher events;

    void cancel(BookingSnapshot booking, BookingStatus next, UUID actor, String reason, String note, Instant at) {
        jdbc.update("update bookings set status=?,cancelled_at=?,cancellation_reason=? where id=?",
                next.name(), at.atOffset(ZoneOffset.UTC), note, booking.id());
        record(booking, booking.status(), next, actor, reason, note, at);
    }

    void record(BookingSnapshot booking, BookingStatus from, BookingStatus to, UUID actor,
                String reason, String note, Instant at) {
        var eventId = UUID.randomUUID();
        jdbc.update("""
                insert into booking_status_events(id,booking_id,from_status,to_status,reason_code,note,changed_by_account_id,changed_at)
                values(?,?,?,?,?,?,?,?)
                """, eventId, booking.id(), from == null ? null : from.name(), to.name(), reason, note, actor, at.atOffset(ZoneOffset.UTC));
        events.publishEvent(new BookingStatusChanged(eventId, booking.id(), booking.bookingCode(), booking.bookingType(),
                booking.courtId(), booking.memberAccountId(), from, to, reason, actor, booking.startsAt(), booking.endsAt(), at));
    }
}
