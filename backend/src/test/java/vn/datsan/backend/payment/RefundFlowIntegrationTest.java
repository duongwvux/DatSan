package vn.datsan.backend.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.datsan.backend.payment.PaymentFixture.as;
import static vn.datsan.backend.payment.PaymentFixture.code;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.ObjectMapper;
import vn.datsan.backend.common.exception.ApiException;
import vn.datsan.backend.payment.dto.RefundResponse;
import vn.datsan.backend.payment.entity.RefundReason;
import vn.datsan.backend.payment.entity.RefundStatus;
import vn.datsan.backend.payment.service.OwnerReceiptService;
import vn.datsan.backend.payment.service.RefundService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RefundFlowIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired RefundService refunds;
    @Autowired OwnerReceiptService receipts;
    @Autowired EntityManager em;

    PaymentFixture data;
    PaymentFixture.Place place;
    UUID member;
    UUID booking;
    String bookingCode;

    @BeforeEach
    void setUp() {
        data = new PaymentFixture(jdbc);
        place = data.place("Chủ sân hoàn tiền");
        member = data.user("Thành viên hoàn tiền", "MEMBER");
        bookingCode = code();
        booking = data.memberBooking(place, member, bookingCode, "HOLD", Instant.now());
        data.paidViaGateway(booking, "CANCELLED");
    }

    @Test
    void ownerRefundsThenMemberConfirmsAndBookingBecomesRefunded() throws Exception {
        Instant before = Instant.now();
        RefundResponse opened = refunds.open(booking, RefundReason.MEMBER_CANCELLED);

        assertThat(opened.status()).isEqualTo(RefundStatus.PENDING);
        assertThat(opened.amountDue()).isEqualTo(PaymentFixture.TOTAL);
        assertThat(opened.refundedAmount()).isNull();
        assertThat(opened.dueAt()).isBetween(before.plus(Duration.ofHours(24)), Instant.now().plus(Duration.ofHours(24)));
        // Gọi lại không tạo khoản hoàn thứ hai.
        assertThat(refunds.open(booking, RefundReason.MEMBER_CANCELLED).id()).isEqualTo(opened.id());
        assertThat(notifications(member, "BOOKING_CANCELLED")).isEqualTo(1);
        assertThat(notifications(place.ownerId(), "REFUND_UPDATED")).isEqualTo(1);

        UUID refundId = opened.id();
        UUID otherOwner = data.place("Chủ sân khác").ownerId();

        mvc.perform(get("/api/v1/owner/refunds").with(as(place.ownerId(), "OWNER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", hasSize(1)))
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.items[0].id").value(refundId.toString()))
            .andExpect(jsonPath("$.items[0].reason").value("MEMBER_CANCELLED"))
            .andExpect(jsonPath("$.items[0].bookingCode").value(bookingCode))
            .andExpect(jsonPath("$.items[0].venueName").value("Sân cầu lông Thành Công"))
            .andExpect(jsonPath("$.items[0].courtName").value("Sân 1"))
            .andExpect(jsonPath("$.items[0].member.fullName").value("Thành viên hoàn tiền"))
            .andExpect(jsonPath("$.items[0].owner.fullName").value("Chủ sân hoàn tiền"));
        mvc.perform(get("/api/v1/owner/refunds").param("status", "COMPLETED").with(as(place.ownerId(), "OWNER")))
            .andExpect(jsonPath("$.items", hasSize(0)));
        mvc.perform(get("/api/v1/owner/refunds").with(as(otherOwner, "OWNER")))
            .andExpect(jsonPath("$.items", hasSize(0)));
        mvc.perform(get("/api/v1/owner/refunds").with(as(member)))
            .andExpect(status().isForbidden());

        // Thành viên chưa thể xác nhận khi chủ sân chưa báo đã hoàn.
        mvc.perform(post("/api/v1/refunds/{id}/member-confirmations", refundId).with(as(member)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("REFUND_NOT_OWNER_CONFIRMED"));

        String key = UUID.randomUUID().toString();
        String refundedAt = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString();
        Map<String, Object> body = Map.of(
            "refundedAmount", PaymentFixture.TOTAL,
            "refundedAt", refundedAt,
            "transferReference", "FT2412050001"
        );

        mvc.perform(complete(refundId, null, body).with(as(place.ownerId(), "OWNER")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors[0].field").value("Idempotency-Key"));
        mvc.perform(complete(refundId, key, Map.of(
                "refundedAmount", 100_000, "refundedAt", refundedAt, "transferReference", "FT1"))
                .with(as(place.ownerId(), "OWNER")))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("REFUND_AMOUNT_MISMATCH"));
        mvc.perform(complete(refundId, key, Map.of(
                "refundedAmount", PaymentFixture.TOTAL,
                "refundedAt", Instant.now().plus(Duration.ofHours(1)).toString(),
                "transferReference", "FT1"))
                .with(as(place.ownerId(), "OWNER")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors[0].field").value("refundedAt"));
        mvc.perform(complete(refundId, key, body).with(as(otherOwner, "OWNER")))
            .andExpect(status().isNotFound());

        mvc.perform(complete(refundId, key, body).with(as(place.ownerId(), "OWNER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("OWNER_CONFIRMED"))
            .andExpect(jsonPath("$.refundedAmount").value((int) PaymentFixture.TOTAL))
            .andExpect(jsonPath("$.refundedAt").value(refundedAt))
            .andExpect(jsonPath("$.transferReference").value("FT2412050001"))
            .andExpect(jsonPath("$.ownerConfirmedAt").isNotEmpty());
        assertThat(notifications(member, "REFUND_UPDATED")).isEqualTo(1);

        // Gửi lại cùng key, cùng nội dung: nhận lại đúng kết quả, không báo thêm.
        mvc.perform(complete(refundId, key, body).with(as(place.ownerId(), "OWNER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("OWNER_CONFIRMED"));
        assertThat(notifications(member, "REFUND_UPDATED")).isEqualTo(1);
        mvc.perform(complete(refundId, key, Map.of(
                "refundedAmount", PaymentFixture.TOTAL, "refundedAt", refundedAt, "transferReference", "KHAC"))
                .with(as(place.ownerId(), "OWNER")))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));
        mvc.perform(complete(refundId, UUID.randomUUID().toString(), body).with(as(place.ownerId(), "OWNER")))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("BOOKING_INVALID_STATE"));

        UUID stranger = data.user("Người lạ", "MEMBER");
        mvc.perform(post("/api/v1/refunds/{id}/member-confirmations", refundId).with(as(stranger)))
            .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/refunds/{id}/member-confirmations", refundId).with(as(member)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("COMPLETED"))
            .andExpect(jsonPath("$.memberConfirmedAt").isNotEmpty());

        em.flush();
        assertThat(data.statusOf(booking)).isEqualTo("REFUNDED");
        assertThat(data.count("""
            select count(*) from booking_status_events
            where booking_id = ? and from_status = 'CANCELLED' and to_status = 'REFUNDED' and changed_by_account_id = ?
            """, booking, member)).isEqualTo(1);
        assertThat(notifications(place.ownerId(), "REFUND_UPDATED")).isEqualTo(2);
        mvc.perform(post("/api/v1/refunds/{id}/member-confirmations", refundId).with(as(member)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("BOOKING_INVALID_STATE"));
    }

    @Test
    void overdueRefundGoesToAdminsWhoOnlyRecordTheResult() throws Exception {
        UUID admin = data.user("Quản trị viên", "MEMBER", "ADMIN");
        RefundResponse opened = refunds.open(booking, RefundReason.OWNER_REJECTED);
        assertThat(opened.dueAt()).isBefore(Instant.now().plus(Duration.ofHours(12)).plusSeconds(5));

        mvc.perform(post("/api/v1/admin/refunds/{id}/resolutions", opened.id())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"note\":\"Đã gọi\",\"contactedParties\":[\"OWNER\"]}")
                .with(as(admin, "ADMIN")))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("BOOKING_INVALID_STATE"));

        Instant later = Instant.now().plus(Duration.ofHours(13));
        assertThat(refunds.escalateOverdue(later)).isGreaterThanOrEqualTo(1);
        assertThat(refunds.escalateOverdue(later)).isZero();
        assertThat(notifications(admin, "REFUND_ESCALATED")).isEqualTo(1);

        mvc.perform(get("/api/v1/admin/refunds").param("escalated", "true").with(as(admin, "ADMIN")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[?(@.id == '" + opened.id() + "')].resolutionDueAt").isNotEmpty());
        mvc.perform(get("/api/v1/admin/refunds").with(as(place.ownerId(), "OWNER")))
            .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/admin/refunds/{id}/resolutions", opened.id())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"note\":\"  \",\"contactedParties\":[]}")
                .with(as(admin, "ADMIN")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors[0].field").value("note"));
        mvc.perform(post("/api/v1/admin/refunds/{id}/resolutions", opened.id())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"note\":\"Đã gọi chủ sân, hẹn hoàn trong hôm nay\",\"contactedParties\":[\"OWNER\",\"MEMBER\"]}")
                .with(as(admin, "ADMIN")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andExpect(jsonPath("$.resolution.note").value("Đã gọi chủ sân, hẹn hoàn trong hôm nay"))
            .andExpect(jsonPath("$.resolution.contactedParties", hasSize(2)));

        // Quản trị viên không xác nhận thay: đơn vẫn chờ hoàn (AT-UCS-40).
        assertThat(data.statusOf(booking)).isEqualTo("CANCELLED");
    }

    @Test
    void guestBookingRefundMustMatchWhatTheOwnerCollected() {
        UUID guest = data.guestBooking(place, code());
        receipts.setGuestReceivedAmount(guest, place.ownerId(), 200_000, Instant.now());
        assertThat(receipts.totalReceived(guest)).isEqualTo(200_000);

        assertThatThrownBy(() -> refunds.recordGuestRefund(guest, 150_000, Instant.now(), null))
            .isInstanceOf(ApiException.class)
            .hasFieldOrPropertyWithValue("code", "REFUND_AMOUNT_MISMATCH");

        RefundResponse refund = refunds.recordGuestRefund(guest, 200_000, Instant.now(), null);
        assertThat(refund.status()).isEqualTo(RefundStatus.COMPLETED);
        assertThat(refund.refundedAmount()).isEqualTo(200_000);
        assertThat(refund.dueAt()).isNull();
    }

    private MockHttpServletRequestBuilder complete(UUID refundId, String key, Map<String, Object> body) throws Exception {
        MockHttpServletRequestBuilder request = post("/api/v1/owner/refunds/{id}/completions", refundId)
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(body));
        return key == null ? request : request.header("Idempotency-Key", key);
    }

    /** Đọc bằng SQL trong cùng transaction của test nên phải đẩy các thay đổi JPA xuống trước. */
    private int notifications(UUID recipient, String type) {
        em.flush();
        return data.count(
            "select count(*) from notifications where recipient_account_id = ? and notification_type = ?",
            recipient, type);
    }
}
