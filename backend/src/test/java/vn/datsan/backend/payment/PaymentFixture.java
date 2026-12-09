package vn.datsan.backend.payment;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Dựng dữ liệu tối thiểu (tài khoản, địa điểm, sân, đơn kèm hóa đơn) bằng SQL cho test của TV3.
 * Ghi nhớ id đã tạo để {@link #cleanup()} xóa lại ở các test không chạy trong transaction.
 */
public class PaymentFixture {
    public static final long TOTAL = 120_000;

    private final JdbcTemplate jdbc;
    private final List<UUID> users = new ArrayList<>();
    private final List<UUID> sports = new ArrayList<>();
    private final List<UUID> venues = new ArrayList<>();
    private final List<UUID> courts = new ArrayList<>();
    private final List<UUID> bookings = new ArrayList<>();

    public record Place(UUID ownerId, UUID venueId, UUID courtId) {
    }

    public PaymentFixture(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public UUID user(String name, String... roles) {
        UUID id = UUID.randomUUID();
        String email = name.toLowerCase().replace(' ', '.') + "." + id.toString().substring(0, 8) + "@tv3.example.org";

        jdbc.update("""
            insert into users (id, full_name, email, normalized_email, phone, status, created_at, updated_at)
            values (?, ?, ?, ?, '+84901234567', 'ACTIVE', now(), now())
            """, id, name, email, email);
        for (String role : roles) {
            jdbc.update("insert into user_roles (user_id, role) values (?, ?)", id, role);
        }
        users.add(id);
        return id;
    }

    public String emailOf(UUID userId) {
        return jdbc.queryForObject("select email from users where id = ?", String.class, userId);
    }

    public Place place(String ownerName) {
        UUID owner = user(ownerName, "MEMBER", "OWNER");
        UUID sport = UUID.randomUUID();
        UUID venue = UUID.randomUUID();
        UUID court = UUID.randomUUID();

        jdbc.update("insert into sports (id, name) values (?, ?)", sport, "Sport " + sport);
        jdbc.update("""
            insert into venues (id, owner_account_id, name, address, status, created_at)
            values (?, ?, 'Sân cầu lông Thành Công', '12 Nguyễn Chí Thanh', 'ACTIVE', now())
            """, venue, owner);
        jdbc.update("""
            insert into courts (id, venue_id, sport_id, court_name, status, created_at)
            values (?, ?, ?, 'Sân 1', 'ACTIVE', now())
            """, court, venue, sport);
        sports.add(sport);
        venues.add(venue);
        courts.add(court);
        return new Place(owner, venue, court);
    }

    /** Đơn thành viên kèm hóa đơn {@link #TOTAL}, giữ chỗ từ {@code holdStartedAt}. */
    public UUID memberBooking(Place place, UUID member, String code, String status, Instant holdStartedAt) {
        Instant start = Instant.now().plusSeconds(2 * 86_400);
        return booking(place, member, code, status, holdStartedAt, start, start.plusSeconds(3600));
    }

    public UUID booking(
            Place place,
            UUID member,
            String code,
            String status,
            Instant holdStartedAt,
            Instant startsAt,
            Instant endsAt
    ) {
        UUID id = UUID.randomUUID();

        jdbc.update("""
            insert into bookings (id, booking_code, court_id, booking_type, member_account_id,
                created_by_account_id, status, starts_at, ends_at, created_at, hold_started_at)
            values (?, ?, ?, 'MEMBER_BOOKING', ?, ?, ?, ?, ?, ?, ?)
            """, id, code, place.courtId(), member, member, status, utc(startsAt), utc(endsAt),
            utc(holdStartedAt), utc(holdStartedAt));
        invoice(id);
        bookings.add(id);
        return id;
    }

    public UUID guestBooking(Place place, String code) {
        UUID id = UUID.randomUUID();
        Instant start = Instant.now().plusSeconds(2 * 86_400);

        jdbc.update("""
            insert into bookings (id, booking_code, court_id, booking_type, member_account_id,
                created_by_account_id, status, starts_at, ends_at, created_at, confirmed_at)
            values (?, ?, ?, 'OWNER_GUEST_BOOKING', null, ?, 'CONFIRMED', ?, ?, now(), now())
            """, id, code, place.courtId(), place.ownerId(), utc(start), utc(start.plusSeconds(3600)));
        jdbc.update("""
            insert into booking_guest_details (booking_id, guest_full_name, guest_date_of_birth, guest_phone)
            values (?, 'Khách vãng lai', '1995-05-05', '+84907654321')
            """, id);
        invoice(id);
        bookings.add(id);
        return id;
    }

    /** Đơn đã thanh toán qua VNPAY: có lần thanh toán, giao dịch thành công và tiền thực nhận, rồi đặt trạng thái. */
    public void paidViaGateway(UUID bookingId, String status) {
        UUID request = UUID.randomUUID();
        UUID transaction = UUID.randomUUID();

        jdbc.update("""
            insert into payment_requests (id, booking_id, provider, txn_ref, amount_due, order_info, payment_url,
                client_ip, created_at, expires_at, status, response_code, completed_at)
            values (?, ?, 'VNPAY', ?, ?, 'Thanh toan', 'https://sandbox.vnpaytest.vn/paymentv2/vpcpay.html',
                '127.0.0.1', now(), now(), 'SUCCEEDED', '00', now())
            """, request, bookingId, "FX" + request.toString().replace("-", ""), TOTAL);
        jdbc.update("""
            insert into payment_transactions (id, provider, gateway_transaction_ref, payment_request_id, booking_id,
                amount, status, received_at)
            values (?, 'VNPAY', ?, ?, ?, ?, 'SUCCEEDED', now())
            """, transaction, "FX-" + transaction, request, bookingId, TOTAL);
        jdbc.update("""
            insert into owner_receipts (id, booking_id, payment_transaction_id, source, amount_received, received_at)
            values (?, ?, ?, 'GATEWAY_PAYMENT', ?, now())
            """, UUID.randomUUID(), bookingId, transaction, TOTAL);
        jdbc.update("update bookings set status = ?, paid_at = now() where id = ?", status, bookingId);
    }

    public String statusOf(UUID bookingId) {
        return jdbc.queryForObject("select status from bookings where id = ?", String.class, bookingId);
    }

    public int count(String sql, Object... args) {
        Integer value = jdbc.queryForObject(sql, Integer.class, args);
        return value == null ? 0 : value;
    }

    /** Xóa dữ liệu đã tạo, theo thứ tự khóa ngoại. */
    public void cleanup() {
        for (UUID booking : bookings) {
            jdbc.update("delete from notifications where booking_id = ?", booking);
            jdbc.update("delete from booking_reminders where booking_id = ?", booking);
            jdbc.update("delete from owner_receipts where booking_id = ?", booking);
            jdbc.update("delete from payment_transactions where booking_id = ?", booking);
            jdbc.update("delete from payment_requests where booking_id = ?", booking);
            jdbc.update("delete from refunds where booking_id = ?", booking);
            jdbc.update("delete from booking_status_events where booking_id = ?", booking);
            jdbc.update("delete from booking_invoices where booking_id = ?", booking);
            jdbc.update("delete from booking_guest_details where booking_id = ?", booking);
            jdbc.update("delete from bookings where id = ?", booking);
        }
        courts.forEach(id -> jdbc.update("delete from courts where id = ?", id));
        venues.forEach(id -> jdbc.update("delete from venues where id = ?", id));
        sports.forEach(id -> jdbc.update("delete from sports where id = ?", id));
        for (UUID user : users) {
            jdbc.update("delete from notifications where recipient_account_id = ?", user);
            jdbc.update("delete from user_roles where user_id = ?", user);
            jdbc.update("delete from users where id = ?", user);
        }
    }

    private void invoice(UUID bookingId) {
        jdbc.update("""
            insert into booking_invoices (id, booking_id, subtotal, discount_amount, total_amount, currency,
                pricing_snapshot, issued_at)
            values (?, ?, ?, 0, ?, 'VND', '{}', now())
            """, UUID.randomUUID(), bookingId, TOTAL, TOTAL);
    }

    public static OffsetDateTime utc(Instant instant) {
        return instant == null ? null : OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    /** Đăng nhập giả bằng JWT với subject là id tài khoản; mặc định vai trò MEMBER. */
    public static RequestPostProcessor as(UUID userId, String... roles) {
        return jwt()
            .jwt(token -> token.subject(userId.toString()))
            .authorities(Arrays.stream(roles.length == 0 ? new String[] {"MEMBER"} : roles)
                .<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .toList());
    }

    /** Mã đơn ngẫu nhiên dạng DSXXXXXXXX (chữ hoa + số). */
    public static String code() {
        return "DS" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
    }
}
