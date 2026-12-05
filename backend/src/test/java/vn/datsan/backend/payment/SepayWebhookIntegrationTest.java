package vn.datsan.backend.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.datsan.backend.payment.PaymentFixture.as;
import static vn.datsan.backend.payment.PaymentFixture.code;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

import tools.jackson.databind.ObjectMapper;
import vn.datsan.backend.booking.entity.BookingStatus;
import vn.datsan.backend.booking.entity.BookingType;
import vn.datsan.backend.booking.event.BookingStatusChanged;
import vn.datsan.backend.notification.service.MailService;

/**
 * Webhook SePay đi qua toàn bộ tầng web và DB thật (H2), không bọc transaction của test để các
 * bước chạy sau commit (email, thông báo theo sự kiện) cũng được kiểm tra.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SepayWebhookIntegrationTest {
    private static final String URL = "/api/v1/payments/sepay/webhook";
    private static final String API_KEY = "Apikey test-sepay-key";
    private static final AtomicLong SEPAY_IDS = new AtomicLong(System.currentTimeMillis());

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired TransactionTemplate transactions;
    @Autowired ApplicationEventPublisher events;
    @MockitoBean MailService mail;

    PaymentFixture data;
    PaymentFixture.Place place;
    UUID member;

    @BeforeEach
    void setUp() {
        data = new PaymentFixture(jdbc);
        place = data.place("Chủ sân webhook");
        member = data.user("Người chơi webhook", "PLAYER");
    }

    @AfterEach
    void tearDown() {
        data.cleanup();
    }

    @Test
    void rejectsRequestsWithoutTheSepayApiKey() throws Exception {
        String code = code();
        data.memberBooking(place, member, code, "HOLD", Instant.now());

        mvc.perform(webhook(null, payload(nextId(), code, PaymentFixture.TOTAL)))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.success").value(false));
        mvc.perform(webhook("Apikey wrong-key", payload(nextId(), code, PaymentFixture.TOTAL)))
            .andExpect(status().isUnauthorized());
        mvc.perform(webhook("Bearer test-sepay-key", payload(nextId(), code, PaymentFixture.TOTAL)))
            .andExpect(status().isUnauthorized());

        assertThat(data.count("select count(*) from payment_transactions where transfer_content like ?", "%" + code + "%"))
            .isZero();
    }

    @Test
    void exactTransferMarksBookingPaidOnceAndNotifiesBothSides() throws Exception {
        String code = code();
        UUID booking = data.memberBooking(place, member, code, "HOLD", Instant.now());
        mvc.perform(post("/api/v1/bookings/{id}/payment-requests", booking).with(as(member)))
            .andExpect(status().isCreated());
        long sepayId = nextId();

        send(payload(sepayId, "MBVCB.3278907687.042153." + code + ".CT tu 0123 toi 0456", PaymentFixture.TOTAL))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.outcome").value("PAID"));

        Map<String, Object> row = jdbc.queryForMap(
            "select status, paid_at, approval_deadline, starts_at from bookings where id = ?", booking);
        assertThat(row.get("status")).isEqualTo("PAID");
        Instant paidAt = instant(row.get("paid_at"));
        assertThat(instant(row.get("approval_deadline"))).isEqualTo(paidAt.plus(Duration.ofHours(24)));

        assertThat(data.count("""
            select count(*) from payment_transactions t join payment_requests r on r.id = t.payment_request_id
            where t.booking_id = ? and t.status = 'SUCCEEDED' and t.gateway_transaction_ref = ?
            """, booking, String.valueOf(sepayId))).isEqualTo(1);
        assertThat(data.count("""
            select count(*) from owner_receipts
            where booking_id = ? and source = 'GATEWAY_TRANSFER' and amount_received = 120000
            """, booking)).isEqualTo(1);
        assertThat(data.count("""
            select count(*) from booking_status_events
            where booking_id = ? and from_status = 'HOLD' and to_status = 'PAID' and reason_code = 'PAYMENT_RECEIVED'
            """, booking)).isEqualTo(1);
        assertThat(data.count("""
            select count(*) from notifications
            where recipient_account_id = ? and booking_id = ? and notification_type = 'BOOKING_PAID'
            """, member, booking)).isEqualTo(1);
        assertThat(data.count("""
            select count(*) from notifications
            where recipient_account_id = ? and booking_id = ? and notification_type = 'BOOKING_PENDING_APPROVAL'
            """, place.ownerId(), booking)).isEqualTo(1);
        // Email gửi sau khi commit.
        verify(mail, timeout(2000)).send(eq(data.emailOf(member)), contains("Đã nhận thanh toán"), anyString());

        // SePay gửi lại đúng giao dịch đó: không ghi thêm, không gửi thêm thông báo.
        send(payload(sepayId, code, PaymentFixture.TOTAL))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.outcome").value("DUPLICATE_WEBHOOK"));
        // Thành viên chuyển thêm lần nữa: lưu để tra cứu, đơn giữ nguyên.
        send(payload(nextId(), code, PaymentFixture.TOTAL))
            .andExpect(jsonPath("$.outcome").value("REQUIRES_REVIEW"));

        assertThat(data.count("select count(*) from payment_transactions where booking_id = ?", booking)).isEqualTo(2);
        assertThat(reviewReasons(booking)).isEqualTo("DUPLICATE_PAYMENT");
        assertThat(data.count("select count(*) from notifications where booking_id = ?", booking)).isEqualTo(2);
    }

    @Test
    void wrongAmountsAreKeptForReviewWithoutChangingTheBooking() throws Exception {
        String underCode = code();
        String overCode = code();
        UUID under = data.memberBooking(place, member, underCode, "HOLD", Instant.now());
        UUID over = data.memberBooking(place, member, overCode, "HOLD", Instant.now());

        send(payload(nextId(), underCode, 48_000)).andExpect(jsonPath("$.outcome").value("REQUIRES_REVIEW"));
        send(payload(nextId(), overCode, 150_000)).andExpect(jsonPath("$.outcome").value("REQUIRES_REVIEW"));

        assertThat(reviewReasons(under)).isEqualTo("UNDERPAID");
        assertThat(reviewReasons(over)).isEqualTo("OVERPAID");
        assertThat(data.statusOf(under)).isEqualTo("HOLD");
        assertThat(data.statusOf(over)).isEqualTo("HOLD");
        assertThat(data.count("select count(*) from owner_receipts where booking_id in (?, ?)", under, over)).isZero();
    }

    @Test
    void transfersWithoutAMatchingBookingAreStoredAsUnmatched() throws Exception {
        long sepayId = nextId();

        send(payload(sepayId, "chuyen tien an trua", 50_000))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.outcome").value("REQUIRES_REVIEW"));

        assertThat(jdbc.queryForObject(
            "select review_reason from payment_transactions where gateway_transaction_ref = ?",
            String.class, String.valueOf(sepayId))).isEqualTo("UNMATCHED_BOOKING");
    }

    @Test
    void findsTheCodeEvenWhenTheBankGluesWordsTogether() throws Exception {
        String code = code();
        UUID booking = data.memberBooking(place, member, code, "HOLD", Instant.now());
        mvc.perform(post("/api/v1/bookings/{id}/payment-requests", booking).with(as(member)))
            .andExpect(status().isCreated());

        send(payload(nextId(), "IBFT" + code.toLowerCase() + "chuyentien", PaymentFixture.TOTAL))
            .andExpect(jsonPath("$.outcome").value("PAID"));

        assertThat(data.statusOf(booking)).isEqualTo("PAID");
    }

    @Test
    void graceAcceptsOldTransfersButNotAfterItEnds() throws Exception {
        String graceCode = code();
        String lateCode = code();
        // 5 phút 30 giây sau khi giữ chỗ: đang chờ đối soát, giao dịch cũ vẫn được nhận.
        UUID grace = data.memberBooking(place, member, graceCode, "PAYMENT_GRACE", Instant.now().minusSeconds(330));
        // 7 phút: quá cả 90 giây chờ, kể cả khi A2 chưa kịp chuyển EXPIRED.
        UUID late = data.memberBooking(place, member, lateCode, "HOLD", Instant.now().minusSeconds(420));

        send(payload(nextId(), graceCode, PaymentFixture.TOTAL)).andExpect(jsonPath("$.outcome").value("PAID"));
        send(payload(nextId(), lateCode, PaymentFixture.TOTAL)).andExpect(jsonPath("$.outcome").value("REQUIRES_REVIEW"));

        assertThat(data.statusOf(grace)).isEqualTo("PAID");
        assertThat(data.statusOf(late)).isEqualTo("HOLD");
        assertThat(reviewReasons(late)).isEqualTo("LATE_PAYMENT");
    }

    @Test
    void transferToAnotherAccountDoesNotPayTheBooking() throws Exception {
        String code = code();
        UUID booking = data.memberBooking(place, member, code, "HOLD", Instant.now());
        mvc.perform(post("/api/v1/bookings/{id}/payment-requests", booking).with(as(member)))
            .andExpect(status().isCreated());

        Map<String, Object> body = payload(nextId(), code, PaymentFixture.TOTAL);
        body.put("accountNumber", "9999999999");
        send(body).andExpect(jsonPath("$.outcome").value("REQUIRES_REVIEW"));

        assertThat(reviewReasons(booking)).isEqualTo("UNMATCHED_BOOKING");
        assertThat(data.statusOf(booking)).isEqualTo("HOLD");
    }

    @Test
    void outgoingTransfersAreIgnored() throws Exception {
        String code = code();
        UUID booking = data.memberBooking(place, member, code, "HOLD", Instant.now());
        Map<String, Object> body = payload(nextId(), code, PaymentFixture.TOTAL);
        body.put("transferType", "out");

        send(body).andExpect(status().isOk()).andExpect(jsonPath("$.outcome").value("IGNORED"));

        assertThat(data.count("select count(*) from payment_transactions where booking_id = ?", booking)).isZero();
    }

    @Test
    void bookingStatusEventsCreateNotificationsAfterCommit() {
        String code = code();
        UUID booking = data.memberBooking(place, member, code, "EXPIRED", Instant.now().minusSeconds(600));

        transactions.executeWithoutResult(status -> events.publishEvent(new BookingStatusChanged(
            UUID.randomUUID(), booking, code, BookingType.MEMBER_BOOKING, place.courtId(), member,
            BookingStatus.PAYMENT_GRACE, BookingStatus.EXPIRED, "GRACE_EXPIRED", null,
            Instant.now(), Instant.now(), Instant.now())));

        assertThat(data.count("""
            select count(*) from notifications
            where recipient_account_id = ? and booking_id = ? and notification_type = 'BOOKING_EXPIRED'
            """, member, booking)).isEqualTo(1);
    }

    private String reviewReasons(UUID booking) {
        return String.join(",", jdbc.queryForList("""
            select review_reason from payment_transactions
            where booking_id = ? and status = 'REQUIRES_REVIEW' order by received_at
            """, String.class, booking));
    }

    private ResultActions send(Map<String, Object> body) throws Exception {
        return mvc.perform(webhook(API_KEY, body));
    }

    private org.springframework.test.web.servlet.RequestBuilder webhook(String authorization, Map<String, Object> body)
            throws Exception {
        var request = post(URL).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        return authorization == null ? request : request.header("Authorization", authorization);
    }

    /** Dạng dữ liệu SePay gửi, kèm trường lạ để chắc webhook bỏ qua trường mới. */
    private static Map<String, Object> payload(long id, String content, long amount) {
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("id", id);
        body.put("gateway", "MBBank");
        body.put("transactionDate", "2026-12-05 14:02:37");
        body.put("accountNumber", "0123456789");
        body.put("code", null);
        body.put("content", content);
        body.put("transferType", "in");
        body.put("transferAmount", amount);
        body.put("accumulated", 19_077_000);
        body.put("subAccount", null);
        body.put("referenceCode", "MBVCB.3278907687");
        body.put("description", "");
        body.put("someFutureField", "ignored");
        return body;
    }

    private static long nextId() {
        return SEPAY_IDS.incrementAndGet();
    }

    private static Instant instant(Object value) {
        if (value instanceof OffsetDateTime offset) {
            return offset.toInstant();
        }
        if (value instanceof java.sql.Timestamp timestamp) {
            return timestamp.toInstant();
        }
        return (Instant) value;
    }
}
