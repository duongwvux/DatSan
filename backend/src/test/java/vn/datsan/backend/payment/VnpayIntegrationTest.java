package vn.datsan.backend.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.datsan.backend.payment.PaymentFixture.as;
import static vn.datsan.backend.payment.PaymentFixture.code;
import static vn.datsan.backend.payment.VnpaySimulator.IPN;
import static vn.datsan.backend.payment.VnpaySimulator.RETURN;
import static vn.datsan.backend.payment.VnpaySimulator.call;
import static vn.datsan.backend.payment.VnpaySimulator.result;
import static vn.datsan.backend.payment.VnpaySimulator.signed;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

import vn.datsan.backend.booking.entity.BookingStatus;
import vn.datsan.backend.booking.entity.BookingType;
import vn.datsan.backend.booking.event.BookingStatusChanged;
import vn.datsan.backend.notification.service.MailService;

/**
 * Kết quả thanh toán VNPAY (IPN, Return URL) đi qua toàn bộ tầng web và DB thật (H2), không bọc
 * transaction của test để các bước chạy sau commit (email, thông báo theo sự kiện) cũng được kiểm tra.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class VnpayIntegrationTest {
    private static final long TOTAL = PaymentFixture.TOTAL;

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate transactions;
    @Autowired ApplicationEventPublisher events;
    @MockitoBean MailService mail;

    PaymentFixture data;
    PaymentFixture.Place place;
    UUID member;

    @BeforeEach
    void setUp() {
        data = new PaymentFixture(jdbc);
        place = data.place("Chủ sân VNPAY");
        member = data.user("Người chơi VNPAY", "PLAYER");
    }

    @AfterEach
    void tearDown() {
        data.cleanup();
    }

    @Test
    void successfulPaymentMarksTheBookingPaidOnceAndNotifiesBothSides() throws Exception {
        UUID booking = data.memberBooking(place, member, code(), "HOLD", Instant.now());
        String txnRef = newPayment(booking);
        Map<String, String> paid = signed(result(txnRef, TOTAL, "00"));

        ipn(paid).andExpect(jsonPath("$.RspCode").value("00")).andExpect(jsonPath("$.Message").value("Confirm Success"));

        Map<String, Object> row = jdbc.queryForMap("select status, paid_at, approval_deadline from bookings where id = ?", booking);
        assertThat(row.get("status")).isEqualTo("PAID");
        Instant paidAt = instant(row.get("paid_at"));
        assertThat(instant(row.get("approval_deadline"))).isEqualTo(paidAt.plus(Duration.ofHours(24)));
        assertThat(data.count("""
            select count(*) from payment_transactions t join payment_requests r on r.id = t.payment_request_id
            where t.booking_id = ? and t.status = 'SUCCEEDED' and t.provider = 'VNPAY'
              and t.gateway_transaction_ref = ? and t.bank_code = 'NCB' and r.status = 'SUCCEEDED'
              and r.response_code = '00'
            """, booking, paid.get("vnp_TransactionNo"))).isEqualTo(1);
        assertThat(data.count("""
            select count(*) from owner_receipts
            where booking_id = ? and source = 'GATEWAY_PAYMENT' and amount_received = 120000
            """, booking)).isEqualTo(1);
        assertThat(data.count("""
            select count(*) from booking_status_events
            where booking_id = ? and from_status = 'HOLD' and to_status = 'PAID' and reason_code = 'PAYMENT_RECEIVED'
            """, booking)).isEqualTo(1);
        assertThat(notifications(member, booking, "BOOKING_PAID")).isEqualTo(1);
        assertThat(notifications(place.ownerId(), booking, "BOOKING_PENDING_APPROVAL")).isEqualTo(1);
        // Email gửi sau khi commit.
        verify(mail, timeout(2000)).send(eq(data.emailOf(member)), contains("Đã nhận thanh toán"), anyString());

        // VNPAY gọi lại IPN, rồi trình duyệt quay về Return URL với cùng dữ liệu: không ghi thêm lần nào.
        ipn(paid).andExpect(jsonPath("$.RspCode").value("02"));
        mvc.perform(call(RETURN, paid))
            .andExpect(status().isFound())
            .andExpect(header().string("Location", "http://localhost:5173/me/bookings/" + booking + "/payment"));
        assertThat(data.count("select count(*) from payment_transactions where booking_id = ?", booking)).isEqualTo(1);
        assertThat(notifications(member, booking, "BOOKING_PAID")).isEqualTo(1);

        mvc.perform(get("/api/v1/bookings/{id}/payment-requests/current", booking).with(as(member)))
            .andExpect(jsonPath("$.status").value("PAID"))
            .andExpect(jsonPath("$.paymentUrl").doesNotExist());
    }

    @Test
    void returnUrlRecordsThePaymentWhenIpnCannotReachTheServer() throws Exception {
        UUID booking = data.memberBooking(place, member, code(), "HOLD", Instant.now());
        String txnRef = newPayment(booking);

        mvc.perform(call(RETURN, signed(result(txnRef, TOTAL, "00"))))
            .andExpect(status().isFound())
            .andExpect(header().string("Location", "http://localhost:5173/me/bookings/" + booking + "/payment"));

        assertThat(data.statusOf(booking)).isEqualTo("PAID");
        ipn(signed(result(txnRef, TOTAL, "00"))).andExpect(jsonPath("$.RspCode").value("02"));
    }

    @Test
    void forgedUnknownOrWrongAmountResultsAreRejected() throws Exception {
        UUID booking = data.memberBooking(place, member, code(), "HOLD", Instant.now());
        String txnRef = newPayment(booking);

        Map<String, String> forged = new HashMap<>(signed(result(txnRef, 1_000, "00")));
        forged.put("vnp_Amount", String.valueOf(TOTAL * 100));
        ipn(forged).andExpect(jsonPath("$.RspCode").value("97"));

        Map<String, String> unsigned = new HashMap<>(result(txnRef, TOTAL, "00"));
        ipn(unsigned).andExpect(jsonPath("$.RspCode").value("97"));

        ipn(signed(result("KHONGCODON123", TOTAL, "00"))).andExpect(jsonPath("$.RspCode").value("01"));
        ipn(signed(result(txnRef, TOTAL - 1_000, "00"))).andExpect(jsonPath("$.RspCode").value("04"));

        mvc.perform(call(RETURN, forged))
            .andExpect(status().isFound())
            .andExpect(header().string("Location", "http://localhost:5173/me/bookings"));

        assertThat(data.statusOf(booking)).isEqualTo("HOLD");
        assertThat(data.count("select count(*) from payment_transactions where booking_id = ?", booking)).isZero();
        assertThat(data.count("select count(*) from payment_requests where booking_id = ? and status = 'PENDING'", booking))
            .isEqualTo(1);
    }

    @Test
    void cancelledPaymentCanBeRetriedWithANewLink() throws Exception {
        UUID booking = data.memberBooking(place, member, code(), "HOLD", Instant.now());
        String first = newPayment(booking);

        ipn(signed(result(first, TOTAL, "24"))).andExpect(jsonPath("$.RspCode").value("00"));

        assertThat(data.statusOf(booking)).isEqualTo("HOLD");
        mvc.perform(get("/api/v1/bookings/{id}/payment-requests/current", booking).with(as(member)))
            .andExpect(jsonPath("$.status").value("FAILED"))
            .andExpect(jsonPath("$.resultMessage").value("Bạn đã hủy giao dịch."))
            .andExpect(jsonPath("$.paymentUrl").doesNotExist());

        String second = newPayment(booking);
        assertThat(second).isNotEqualTo(first);
        mvc.perform(get("/api/v1/bookings/{id}/payment-requests/current", booking).with(as(member)))
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andExpect(jsonPath("$.paymentUrl").isNotEmpty());

        ipn(signed(result(second, TOTAL, "00"))).andExpect(jsonPath("$.RspCode").value("00"));
        assertThat(data.statusOf(booking)).isEqualTo("PAID");
        // Kết quả của lần đã hủy mà VNPAY gửi lại không làm gì thêm.
        ipn(signed(result(first, TOTAL, "24"))).andExpect(jsonPath("$.RspCode").value("02"));
    }

    @Test
    void paymentWithinGraceIsAcceptedButLatePaymentIsKeptForRefund() throws Exception {
        UUID inGrace = data.memberBooking(place, member, code(), "HOLD", Instant.now().minusSeconds(200));
        UUID late = data.memberBooking(place, member, code(), "HOLD", Instant.now().minusSeconds(200));
        String inGraceRef = newPayment(inGrace);
        String lateRef = newPayment(late);
        // Khách trả tiền xong thì kết quả mới về: một đơn đang trong 90 giây chờ, một đơn đã quá hạn.
        jdbc.update("update bookings set hold_started_at = ? where id = ?", PaymentFixture.utc(Instant.now().minusSeconds(330)), inGrace);
        jdbc.update("update bookings set hold_started_at = ? where id = ?", PaymentFixture.utc(Instant.now().minusSeconds(420)), late);

        ipn(signed(result(inGraceRef, TOTAL, "00"))).andExpect(jsonPath("$.RspCode").value("00"));
        ipn(signed(result(lateRef, TOTAL, "00"))).andExpect(jsonPath("$.RspCode").value("00"));

        assertThat(data.statusOf(inGrace)).isEqualTo("PAID");
        assertThat(data.statusOf(late)).isEqualTo("HOLD");
        assertThat(reviewReasons(late)).isEqualTo("LATE_PAYMENT");
        assertThat(data.count("select count(*) from owner_receipts where booking_id = ?", late)).isZero();
    }

    @Test
    void secondSuccessfulPaymentIsKeptForRefund() throws Exception {
        UUID booking = data.memberBooking(place, member, code(), "HOLD", Instant.now());
        // Mở thanh toán ở hai tab và trả tiền cả hai.
        String first = newPayment(booking);
        String second = newPayment(booking);

        ipn(signed(result(first, TOTAL, "00"))).andExpect(jsonPath("$.RspCode").value("00"));
        ipn(signed(result(second, TOTAL, "00"))).andExpect(jsonPath("$.RspCode").value("00"));

        assertThat(data.statusOf(booking)).isEqualTo("PAID");
        assertThat(reviewReasons(booking)).isEqualTo("DUPLICATE_PAYMENT");
        assertThat(data.count("select count(*) from owner_receipts where booking_id = ?", booking)).isEqualTo(1);
    }

    @Test
    void bookingStatusEventsCreateNotificationsAfterCommit() {
        String code = code();
        UUID booking = data.memberBooking(place, member, code, "EXPIRED", Instant.now().minusSeconds(600));

        transactions.executeWithoutResult(status -> events.publishEvent(new BookingStatusChanged(
            UUID.randomUUID(), booking, code, BookingType.MEMBER_BOOKING, place.courtId(), member,
            BookingStatus.PAYMENT_GRACE, BookingStatus.EXPIRED, "GRACE_EXPIRED", null,
            Instant.now(), Instant.now(), Instant.now())));

        assertThat(notifications(member, booking, "BOOKING_EXPIRED")).isEqualTo(1);
    }

    /** Thành viên bấm "Thanh toán qua VNPAY"; trả về mã giao dịch của lần thanh toán đó. */
    private String newPayment(UUID booking) throws Exception {
        mvc.perform(post("/api/v1/bookings/{id}/payment-requests", booking).with(as(member)))
            .andExpect(status().isCreated());
        return jdbc.queryForObject(
            "select txn_ref from payment_requests where booking_id = ? order by created_at desc limit 1",
            String.class, booking);
    }

    private ResultActions ipn(Map<String, String> params) throws Exception {
        return mvc.perform(call(IPN, params)).andExpect(status().isOk());
    }

    private int notifications(UUID recipient, UUID booking, String type) {
        return data.count("""
            select count(*) from notifications
            where recipient_account_id = ? and booking_id = ? and notification_type = ?
            """, recipient, booking, type);
    }

    private String reviewReasons(UUID booking) {
        return String.join(",", jdbc.queryForList("""
            select review_reason from payment_transactions
            where booking_id = ? and status = 'REQUIRES_REVIEW' order by received_at
            """, String.class, booking));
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
