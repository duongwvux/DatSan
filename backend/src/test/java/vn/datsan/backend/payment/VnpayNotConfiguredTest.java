package vn.datsan.backend.payment;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.datsan.backend.payment.PaymentFixture.as;
import static vn.datsan.backend.payment.PaymentFixture.code;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** Chưa có TMN code/hash secret (chưa đăng ký sandbox): không phát link, không nhận kết quả nào. */
@SpringBootTest(properties = {"datsan.payment.vnpay.tmn-code=", "datsan.payment.vnpay.hash-secret="})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class VnpayNotConfiguredTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    @Test
    void noPaymentLinkAndNoCallbackIsTrusted() throws Exception {
        PaymentFixture data = new PaymentFixture(jdbc);
        UUID member = data.user("Người chơi", "MEMBER");
        UUID booking = data.memberBooking(data.place("Chủ sân"), member, code(), "HOLD", Instant.now());

        mvc.perform(post("/api/v1/bookings/{id}/payment-requests", booking).with(as(member)))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"));
        mvc.perform(get(VnpaySimulator.IPN).param("vnp_TxnRef", "X").param("vnp_SecureHash", ""))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.RspCode").value("97"));
    }
}
