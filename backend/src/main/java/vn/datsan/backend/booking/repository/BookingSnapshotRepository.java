package vn.datsan.backend.booking.repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.booking.entity.Booking;
import vn.datsan.backend.booking.entity.BookingStatus;
import vn.datsan.backend.booking.entity.BookingType;
import vn.datsan.backend.booking.service.BookingSnapshot;

/**
 * Đọc đơn kèm sân, địa điểm, tổng hóa đơn bằng SQL. Các bảng venues, booking_invoices chưa có
 * entity nên đọc thẳng; chỉ đọc, không ghi.
 */
@Repository
@RequiredArgsConstructor
public class BookingSnapshotRepository {
    private static final String SELECT = """
        select b.id, b.booking_code, b.booking_type, b.status, b.member_account_id, b.court_id,
               c.court_name, c.venue_id, v.name as venue_name, v.owner_account_id,
               b.starts_at, b.ends_at, b.created_at, b.hold_started_at, b.grace_deadline,
               b.paid_at, b.approval_deadline, i.total_amount
        from bookings b
        join courts c on c.id = b.court_id
        join venues v on v.id = c.venue_id
        left join booking_invoices i on i.booking_id = b.id
        """;

    private final JdbcTemplate jdbc;

    public Optional<BookingSnapshot> findById(UUID id) {
        return jdbc.query(SELECT + " where b.id = ?", MAPPER, id).stream().findFirst();
    }

    /** Đơn thành viên đã xác nhận, giờ bắt đầu trong (from, to]. Dùng cho nhắc lịch A6. */
    public List<BookingSnapshot> findConfirmedMemberBookingsStartingBetween(Instant from, Instant to) {
        return jdbc.query(
            SELECT + """
                 where b.status = 'CONFIRMED' and b.booking_type = 'MEMBER_BOOKING'
                   and b.starts_at > ? and b.starts_at <= ?
                 order by b.starts_at
                """,
            MAPPER, utc(from), utc(to)
        );
    }

    /** Đơn đã xác nhận, chưa chốt kết quả, giờ kết thúc trong (from, to]. Dùng cho nhắc chốt A5. */
    public List<BookingSnapshot> findConfirmedBookingsEndedBetween(Instant from, Instant to) {
        return jdbc.query(
            SELECT + """
                 where b.status = 'CONFIRMED' and b.result_recorded_at is null
                   and b.ends_at > ? and b.ends_at <= ?
                 order by b.ends_at
                """,
            MAPPER, utc(from), utc(to)
        );
    }

    private static final RowMapper<BookingSnapshot> MAPPER = BookingSnapshotRepository::map;

    private static BookingSnapshot map(ResultSet rs, int row) throws SQLException {
        BookingType type = BookingType.valueOf(rs.getString("booking_type"));
        Instant holdExpiresAt = Booking.holdExpiry(
            type, instant(rs, "hold_started_at"), instant(rs, "created_at"));
        BigDecimal total = rs.getBigDecimal("total_amount");

        return new BookingSnapshot(
            rs.getObject("id", UUID.class),
            rs.getString("booking_code"),
            type,
            BookingStatus.valueOf(rs.getString("status")),
            rs.getObject("member_account_id", UUID.class),
            rs.getObject("court_id", UUID.class),
            rs.getString("court_name"),
            rs.getObject("venue_id", UUID.class),
            rs.getString("venue_name"),
            rs.getObject("owner_account_id", UUID.class),
            instant(rs, "starts_at"),
            instant(rs, "ends_at"),
            holdExpiresAt,
            Booking.graceExpiry(instant(rs, "grace_deadline"), holdExpiresAt),
            instant(rs, "paid_at"),
            instant(rs, "approval_deadline"),
            total == null ? null : total.longValueExact()
        );
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    /** PostgreSQL JDBC không nhận Instant làm tham số; truyền OffsetDateTime UTC. */
    private static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
