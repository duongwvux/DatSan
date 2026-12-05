package vn.datsan.backend.venue.repository;

import java.time.Instant;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class CourtScheduleRepository {
    private final JdbcClient jdbc;

    public record Hours(boolean open, LocalTime opensAt, LocalTime closesAt) {}
    public record Block(Instant startsAt, Instant endsAt) {}

    public Optional<Hours> hoursForDay(UUID courtId, int weekday) {
        return jdbc.sql("""
                select c.status = 'ACTIVE' and v.status = 'ACTIVE' and h.is_closed = false as open_today,
                       h.opens_at, h.closes_at
                from courts c
                join venues v on v.id = c.venue_id
                left join court_opening_hours h on h.court_id = c.id and h.weekday = :weekday
                where c.id = :courtId
                """)
                .param("courtId", courtId).param("weekday", weekday)
                .query((rs, row) -> new Hours(rs.getBoolean("open_today"),
                        rs.getObject("opens_at", LocalTime.class), rs.getObject("closes_at", LocalTime.class)))
                .optional();
    }

    public List<Block> overlappingBlocks(UUID courtId, Instant start, Instant end) {
        return jdbc.sql("""
                select starts_at, ends_at from court_blocks
                where court_id = :courtId and starts_at < :end and ends_at > :start
                """)
                .param("courtId", courtId).param("start", start.atOffset(ZoneOffset.UTC))
                .param("end", end.atOffset(ZoneOffset.UTC))
                .query((rs, row) -> new Block(rs.getObject("starts_at", OffsetDateTime.class).toInstant(),
                        rs.getObject("ends_at", OffsetDateTime.class).toInstant()))
                .list();
    }
}
