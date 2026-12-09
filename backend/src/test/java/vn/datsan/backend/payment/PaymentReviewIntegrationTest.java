package vn.datsan.backend.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.datsan.backend.payment.PaymentFixture.as;
import static vn.datsan.backend.payment.PaymentFixture.code;
import static vn.datsan.backend.payment.VnpaySimulator.IPN;
import static vn.datsan.backend.payment.VnpaySimulator.call;
import static vn.datsan.backend.payment.VnpaySimulator.result;
import static vn.datsan.backend.payment.VnpaySimulator.signed;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import vn.datsan.backend.notification.service.MailService;

/**
 * Khoản khách đã trả mà đơn không chuyển PAID (trả sau hạn giữ chỗ, trả trùng): khách và quản trị viên
 * được báo, trang thanh toán không báo nhầm "đã thanh toán", quản trị viên ghi nhận đã hoàn đúng một lần.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PaymentReviewIntegrationTest {
    private static final long TOTAL = PaymentFixture.TOTAL;
    private static final String REVIEWS = "/api/v1/admin/payment-reviews";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean MailService mail;

    PaymentFixture data;
    PaymentFixture.Place place;
    UUID member;
    UUID admin;

    @BeforeEach
    void setUp() {
        data = new PaymentFixture(jdbc);
        place = data.place("Chủ sân hoàn tiền");
        member = data.user("Người chơi hoàn tiền", "MEMBER");
        admin = data.user("Quản trị hoàn tiền", "ADMIN");
    }

    @AfterEach
    void tearDown() {
        data.cleanup();
    }

    @Test
    void latePaymentIsReportedAndRefundedOnceByAnAdmin() throws Exception {
        UUID booking = data.memberBooking(place, member, code(), "HOLD", Instant.now());
        String txnRef = newPayment(booking);
        // Khách trả xong thì đơn đã quá cả 5 phút giữ chỗ lẫn 90 giây chờ.
        jdbc.update("update bookings set hold_started_at = ? where id = ?",
            PaymentFixture.utc(Instant.now().minusSeconds(420)), booking);
        mvc.perform(call(IPN, signed(result(txnRef, TOTAL, "00")))).andExpect(jsonPath("$.RspCode").value("00"));

        assertThat(notifications(member, booking, "REFUND_UPDATED")).isEqualTo(1);
        assertThat(notifications(admin, booking, "SYSTEM")).isEqualTo(1);
        mvc.perform(get("/api/v1/bookings/{id}/payment-requests/current", booking).with(as(member)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("REFUND_PENDING"))
            .andExpect(jsonPath("$.resultMessage").value(containsString("hết hạn giữ chỗ")));

        UUID transaction = transactionOf(booking);
        mvc.perform(get(REVIEWS).with(as(admin, "ADMIN")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[?(@.transactionId == '%s')].reason", transaction).value(hasItem("LATE_PAYMENT")))
            .andExpect(jsonPath("$.items[?(@.transactionId == '%s')].member.fullName", transaction)
                .value(hasItem("Người chơi hoàn tiền")));

        mvc.perform(refund(transaction, "{\"note\":\"  \"}").with(as(admin, "ADMIN")))
            .andExpect(status().isBadRequest());
        mvc.perform(refund(transaction, "{\"note\":\"Chuyển trả MB 123\"}").with(as(member)))
            .andExpect(status().isForbidden());
        mvc.perform(refund(transaction, "{\"note\":\"  Chuyển trả MB 123 \"}").with(as(admin, "ADMIN")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.refund.note").value("Chuyển trả MB 123"))
            .andExpect(jsonPath("$.refund.refundedAt").isNotEmpty());
        mvc.perform(refund(transaction, "{\"note\":\"Lần hai\"}").with(as(admin, "ADMIN")))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("PAYMENT_ALREADY_REFUNDED"));

        assertThat(notifications(member, booking, "REFUND_UPDATED")).isEqualTo(2);
        assertThat(data.count("select count(*) from payment_transactions where id = ? and refunded_by_admin_id = ?",
            transaction, admin)).isEqualTo(1);
        mvc.perform(get("/api/v1/bookings/{id}/payment-requests/current", booking).with(as(member)))
            .andExpect(jsonPath("$.status").value("REFUNDED"));
        mvc.perform(get(REVIEWS).param("refunded", "true").with(as(admin, "ADMIN")))
            .andExpect(jsonPath("$.items[?(@.transactionId == '%s')].refund.note", transaction)
                .value(hasItem("Chuyển trả MB 123")));
        mvc.perform(get(REVIEWS).with(as(admin, "ADMIN")))
            .andExpect(jsonPath("$.items[?(@.transactionId == '%s')]", transaction).value(empty()));
        assertThat(data.statusOf(booking)).isEqualTo("HOLD");
    }

    @Test
    void duplicatePaymentIsExplainedAndOnlyReviewItemsCanBeRefunded() throws Exception {
        UUID booking = data.memberBooking(place, member, code(), "HOLD", Instant.now());
        String first = newPayment(booking);
        String second = newPayment(booking);
        mvc.perform(call(IPN, signed(result(first, TOTAL, "00")))).andExpect(jsonPath("$.RspCode").value("00"));
        mvc.perform(call(IPN, signed(result(second, TOTAL, "00")))).andExpect(jsonPath("$.RspCode").value("00"));

        mvc.perform(get("/api/v1/bookings/{id}/payment-requests/current", booking).with(as(member)))
            .andExpect(jsonPath("$.status").value("REFUND_PENDING"))
            .andExpect(jsonPath("$.resultMessage").value(containsString("đã được thanh toán trước đó")));
        assertThat(notifications(member, booking, "BOOKING_PAID")).isEqualTo(1);
        assertThat(notifications(member, booking, "REFUND_UPDATED")).isEqualTo(1);

        UUID succeeded = jdbc.queryForObject(
            "select id from payment_transactions where booking_id = ? and status = 'SUCCEEDED'", UUID.class, booking);
        mvc.perform(refund(succeeded, "{\"note\":\"Nhầm\"}").with(as(admin, "ADMIN")))
            .andExpect(status().isNotFound());
        mvc.perform(refund(UUID.randomUUID(), "{\"note\":\"Không có\"}").with(as(admin, "ADMIN")))
            .andExpect(status().isNotFound());
        assertThat(data.statusOf(booking)).isEqualTo("PAID");
    }

    private String newPayment(UUID booking) throws Exception {
        mvc.perform(post("/api/v1/bookings/{id}/payment-requests", booking).with(as(member)))
            .andExpect(status().isCreated());
        return jdbc.queryForObject(
            "select txn_ref from payment_requests where booking_id = ? order by created_at desc limit 1",
            String.class, booking);
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder refund(UUID transaction, String body) {
        return post(REVIEWS + "/{id}/refunds", transaction).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private UUID transactionOf(UUID booking) {
        return jdbc.queryForObject(
            "select id from payment_transactions where booking_id = ? and status = 'REQUIRES_REVIEW'", UUID.class, booking);
    }

    private int notifications(UUID recipient, UUID booking, String type) {
        return data.count("""
            select count(*) from notifications
            where recipient_account_id = ? and booking_id = ? and notification_type = ?
            """, recipient, booking, type);
    }
}
