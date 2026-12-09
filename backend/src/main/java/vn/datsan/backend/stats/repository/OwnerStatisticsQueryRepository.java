package vn.datsan.backend.stats.repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import lombok.RequiredArgsConstructor;

/**
 * Truy vấn tổng hợp cho thống kê doanh thu, hoa hồng và tỷ lệ lấp đầy của chủ sân (UC-16).
 * Chỉ đọc qua SQL từ bookings, booking_invoices, owner_receipts, refunds, courts và court_blocks.
 */
@Repository
@RequiredArgsConstructor
public class OwnerStatisticsQueryRepository {
    private final JdbcTemplate jdbc;

    public record BookingFact(
            UUID bookingId,
            String bookingCode,
            String bookingType,
            String status,
            Instant startsAt,
            Instant endsAt,
            long invoicedTotal,
            long actualReceived,
            long refundedAmount
    ) {
    }

    public record BlockInterval(UUID courtId, Instant startsAt, Instant endsAt) {
    }

    public List<BookingFact> findVenueBookingsStartingIn(UUID venueId, Instant fromInclusive, Instant toExclusive) {
        return jdbc.query("""
                select b.id, b.booking_code, b.booking_type, b.status, b.starts_at, b.ends_at,
                       coalesce(i.total_amount, 0) as invoiced_total,
                       coalesce((select sum(r.amount_received) from owner_receipts r where r.booking_id = b.id), 0) as actual_received,
                       coalesce((select rf.amount_refunded from refunds rf where rf.booking_id = b.id and rf.status <> 'PENDING'), 0) as refunded_amount
                from bookings b
                join courts c on c.id = b.court_id
                left join booking_invoices i on i.booking_id = b.id
                where c.venue_id = ?
                  and b.starts_at >= ? and b.starts_at < ?
                order by b.starts_at asc
                """,
                OwnerStatisticsQueryRepository::mapBookingFact,
                venueId, utc(fromInclusive), utc(toExclusive)
        );
    }

    public List<BookingFact> findSettledBookingsEndingIn(UUID venueId, Instant fromInclusive, Instant toExclusive) {
        return jdbc.query("""
                select b.id, b.booking_code, b.booking_type, b.status, b.starts_at, b.ends_at,
                       coalesce(i.total_amount, 0) as invoiced_total,
                       coalesce((select sum(r.amount_received) from owner_receipts r where r.booking_id = b.id), 0) as actual_received,
                       0 as refunded_amount
                from bookings b
                join courts c on c.id = b.court_id
                left join booking_invoices i on i.booking_id = b.id
                where c.venue_id = ?
                  and b.status in ('COMPLETED', 'NO_SHOW')
                  and b.ends_at >= ? and b.ends_at < ?
                order by b.ends_at desc
                """,
                OwnerStatisticsQueryRepository::mapBookingFact,
                venueId, utc(fromInclusive), utc(toExclusive)
        );
    }

    public int countPendingApprovalBookings(UUID venueId) {
        Integer count = jdbc.queryForObject("""
                select count(*)
                from bookings b
                join courts c on c.id = b.court_id
                where c.venue_id = ? and b.status = 'PAID'
                """, Integer.class, venueId);
        return count == null ? 0 : count;
    }

    public List<BlockInterval> findActiveCourtBlocksOverlapping(
            UUID venueId,
            Instant fromInclusive,
            Instant toExclusive
    ) {
        return jdbc.query("""
                select cb.court_id, cb.starts_at, cb.ends_at
                from court_blocks cb
                join courts c on c.id = cb.court_id
                where c.venue_id = ?
                  and c.status = 'ACTIVE'
                  and cb.starts_at < ? and cb.ends_at > ?
                """,
                (rs, row) -> new BlockInterval(
                        rs.getObject("court_id", UUID.class),
                        rs.getObject("starts_at", OffsetDateTime.class).toInstant(),
                        rs.getObject("ends_at", OffsetDateTime.class).toInstant()
                ),
                venueId, utc(toExclusive), utc(fromInclusive)
        );
    }

    private static BookingFact mapBookingFact(ResultSet rs, int row) throws SQLException {
        return new BookingFact(
                rs.getObject("id", UUID.class),
                rs.getString("booking_code"),
                rs.getString("booking_type"),
                rs.getString("status"),
                rs.getObject("starts_at", OffsetDateTime.class).toInstant(),
                rs.getObject("ends_at", OffsetDateTime.class).toInstant(),
                toLong(rs.getBigDecimal("invoiced_total")),
                toLong(rs.getBigDecimal("actual_received")),
                toLong(rs.getBigDecimal("refunded_amount"))
        );
    }

    private static long toLong(BigDecimal value) {
        return value == null ? 0L : value.longValue();
    }

    private static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
