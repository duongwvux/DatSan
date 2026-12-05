package vn.datsan.backend.booking.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import vn.datsan.backend.realtime.CourtAvailabilityChanged;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BookingHoldExpiry {
    static final Duration HOLD = Duration.ofMinutes(5);
    static final Duration GRACE = Duration.ofSeconds(90);
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    // Older rows may only have created_at. Their deadlines follow the same policy.
    private static final String DUE = """
            select id, court_id, starts_at, ends_at, status, coalesce(hold_started_at, created_at) as started, grace_deadline
            from bookings where booking_type = 'MEMBER_BOOKING'
            and ((status = 'HOLD' and coalesce(hold_started_at, created_at) <= ?)
              or (status = 'PAYMENT_GRACE' and (grace_deadline <= ?
                or (grace_deadline is null and coalesce(hold_started_at, created_at) <= ?))))
            """;

    @Scheduled(fixedRate = 15000)
    @Transactional
    public void sweep() {
        advance(clock.instant(), "", null, null);
    }

    @Transactional
    public void refreshCourt(UUID court, String discountCode, Instant now) {
        String scope = " and court_id = ?";
        if (discountCode != null) {
            scope = " and (court_id = ? or discount_code_id in (select id from discount_codes where code = ?))";
        }
        advance(now, scope, court, discountCode);
    }

    private record DueBooking(UUID id, UUID courtId, Instant startAt, Instant endAt,
                              String status, Instant holdEnd, Instant graceEnd) {}

    private void advance(Instant now, String scope, UUID court, String code) {
        var at = now.atOffset(ZoneOffset.UTC);
        var params = new java.util.ArrayList<Object>();
        params.add(at.minus(HOLD));
        params.add(at);
        params.add(at.minus(HOLD).minus(GRACE));
        if (court != null) params.add(court);
        if (code != null) params.add(code);
        var due = jdbc.query(DUE + scope + " order by id for update", (rs, row) -> {
            var holdEnd = rs.getObject("started", OffsetDateTime.class).toInstant().plus(HOLD);
            var deadline = rs.getObject("grace_deadline", OffsetDateTime.class);
            return new DueBooking(rs.getObject("id", UUID.class), rs.getObject("court_id", UUID.class),
                    rs.getObject("starts_at", OffsetDateTime.class).toInstant(),
                    rs.getObject("ends_at", OffsetDateTime.class).toInstant(), rs.getString("status"),
                    holdEnd, deadline == null ? holdEnd.plus(GRACE) : deadline.toInstant());
        }, params.toArray());
        for (var booking : due) {
            if ("HOLD".equals(booking.status())) {
                transition(booking.id(), "HOLD", "PAYMENT_GRACE", booking.holdEnd());
            }
            if (!now.isBefore(booking.graceEnd()) &&
                    transition(booking.id(), "PAYMENT_GRACE", "EXPIRED", booking.graceEnd())) {
                events.publishEvent(new CourtAvailabilityChanged(
                        booking.courtId(), booking.startAt(), booking.endAt(), true));
            }
        }
    }

    private boolean transition(UUID id, String from, String to, Instant effectiveAt) {
        if (jdbc.update("update bookings set status = ? where id = ? and status = ?", to, id, from) == 1) {
            jdbc.update("""
                    insert into booking_status_events(id, booking_id, from_status, to_status, changed_at)
                    values (?, ?, ?, ?, ?)
                    """, UUID.randomUUID(), id, from, to, effectiveAt.atOffset(ZoneOffset.UTC));
            return true;
        }
        return false;
    }
}
