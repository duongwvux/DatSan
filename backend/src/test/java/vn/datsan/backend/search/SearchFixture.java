package vn.datsan.backend.search;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;

/** Dựng địa điểm, sân con, đơn và đánh giá bằng SQL cho test của TV1. Dùng trong test có @Transactional. */
public class SearchFixture {
    private final JdbcTemplate jdbc;

    public SearchFixture(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public UUID user(String name) {
        UUID id = UUID.randomUUID();
        String email = "tv1." + id + "@example.org";
        jdbc.update("""
                insert into users (id, full_name, email, normalized_email, phone, status, created_at, updated_at)
                values (?, ?, ?, ?, '+84901234567', 'ACTIVE', now(), now())
                """, id, name, email, email);
        jdbc.update("insert into user_roles (user_id, role) values (?, 'PLAYER')", id);
        return id;
    }

    public UUID sport(String name) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into sports (id, name) values (?, ?)", id, name);
        return id;
    }

    public UUID venue(String name, String district, Double lat, Double lng, String status) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into venues (id, owner_account_id, name, address, district, latitude, longitude,
                    contact_phone, description, status, created_at)
                values (?, ?, ?, ?, ?, ?, ?, '+84241234567', 'Giới thiệu', ?, now())
                """, id, user("Chủ " + name), name, "Số 1 phố " + name, district, lat, lng, status);
        return id;
    }

    public UUID court(UUID venue, UUID sport, String name, String status) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into courts (id, venue_id, sport_id, court_name, status, created_at)
                values (?, ?, ?, ?, ?, now())
                """, id, venue, sport, name, status);
        return id;
    }

    public void hours(UUID court, int weekday, String opens, String closes, boolean closed) {
        jdbc.update("""
                insert into court_opening_hours (id, court_id, weekday, opens_at, closes_at, is_closed)
                values (?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), court, weekday, opens, closes, closed);
    }

    /** Đơn thành viên đã chơi xong hôm qua, ở trạng thái {@code status}. */
    public UUID booking(UUID court, UUID member, String status) {
        UUID id = UUID.randomUUID();
        Instant start = Instant.now().minusSeconds(86_400);
        jdbc.update("""
                insert into bookings (id, booking_code, court_id, booking_type, member_account_id,
                    created_by_account_id, status, starts_at, ends_at, created_at)
                values (?, ?, ?, 'MEMBER_BOOKING', ?, ?, ?, ?, ?, ?)
                """, id, "TV1" + id.toString().substring(0, 8), court, member, member, status,
                utc(start), utc(start.plusSeconds(3600)), utc(start.minusSeconds(86_400)));
        return id;
    }

    public UUID review(UUID booking, UUID member, int rating, Instant createdAt) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into reviews (id, booking_id, member_account_id, rating, comment, created_at)
                values (?, ?, ?, ?, 'Sân đẹp', ?)
                """, id, booking, member, rating, utc(createdAt));
        return id;
    }

    /** Đơn COMPLETED kèm một đánh giá {@code rating} sao của một thành viên mới. */
    public void rated(UUID court, int rating) {
        UUID member = user("Người chơi");
        review(booking(court, member, "COMPLETED"), member, rating, Instant.now());
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
