package vn.datsan.backend.payment;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.datsan.backend.payment.PaymentFixture.as;
import static vn.datsan.backend.payment.PaymentFixture.code;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PaymentRequestApiTest {
    private static final String URL = "/api/v1/bookings/{id}/payment-requests";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;

    PaymentFixture data;
    PaymentFixture.Place place;
    UUID member;

    @BeforeEach
    void setUp() {
        data = new PaymentFixture(jdbc);
        place = data.place("Chủ sân");
        member = data.user("Người chơi", "PLAYER");
    }

    @Test
    void createsVietQrOnceAndReturnsTheSameRequestAfterwards() throws Exception {
        String code = code();
        Instant holdStart = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        UUID booking = data.memberBooking(place, member, code, "HOLD", holdStart);

        mvc.perform(get(URL + "/current", booking).with(as(member)))
            .andExpect(status().isNotFound());

        String body = mvc.perform(post(URL, booking).with(as(member)))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", endsWith("/payment-requests/current")))
            .andExpect(jsonPath("$.bookingId").value(booking.toString()))
            .andExpect(jsonPath("$.amount").value((int) PaymentFixture.TOTAL))
            .andExpect(jsonPath("$.currency").value("VND"))
            .andExpect(jsonPath("$.transferContent").value(code))
            .andExpect(jsonPath("$.bankName").value("MB Bank"))
            .andExpect(jsonPath("$.accountNumber").value("0123456789"))
            .andExpect(jsonPath("$.accountHolder").value("CONG TY DATSAN"))
            .andExpect(jsonPath("$.qrImageUrl").value(containsString(
                "https://img.vietqr.io/image/970422-0123456789-compact2.png?amount=120000&addInfo=" + code)))
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andExpect(jsonPath("$.expiresAt").value(holdStart.plusSeconds(300).toString()))
            .andReturn().getResponse().getContentAsString();
        JsonNode created = json.readTree(body);

        mvc.perform(post(URL, booking).with(as(member)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(created.get("id").asString()));
        mvc.perform(get(URL + "/current", booking).with(as(member)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(created.get("id").asString()))
            .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void noNewQrOnceTheHoldIsOver() throws Exception {
        // Còn HOLD trong DB nhưng đã quá 5 phút: coi như đã sang chờ đối soát dù A1 chưa chạy.
        UUID lateHold = data.memberBooking(place, member, code(), "HOLD", Instant.now().minusSeconds(330));
        UUID grace = data.memberBooking(place, member, code(), "PAYMENT_GRACE", Instant.now().minusSeconds(330));

        mvc.perform(post(URL, lateHold).with(as(member)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("PAYMENT_GRACE_NO_NEW_REQUEST"));
        mvc.perform(post(URL, grace).with(as(member)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("PAYMENT_GRACE_NO_NEW_REQUEST"));
    }

    @Test
    void paidOrCancelledBookingsCannotRequestPayment() throws Exception {
        UUID paid = data.memberBooking(place, member, code(), "HOLD", Instant.now());
        data.paidViaGateway(paid, "PAID");
        UUID cancelled = data.memberBooking(place, member, code(), "CANCELLED", Instant.now());

        mvc.perform(post(URL, paid).with(as(member)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("BOOKING_INVALID_STATE"));
        mvc.perform(post(URL, cancelled).with(as(member)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("BOOKING_INVALID_STATE"));
    }

    @Test
    void otherPeoplesAndGuestBookingsLookMissing() throws Exception {
        UUID booking = data.memberBooking(place, member, code(), "HOLD", Instant.now());
        UUID stranger = data.user("Người lạ", "PLAYER");
        UUID guest = data.guestBooking(place, code());

        mvc.perform(post(URL, booking))
            .andExpect(status().isUnauthorized());
        mvc.perform(post(URL, booking).with(as(stranger)))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mvc.perform(post(URL, guest).with(as(place.ownerId())))
            .andExpect(status().isNotFound());
        mvc.perform(post(URL, UUID.randomUUID()).with(as(member)))
            .andExpect(status().isNotFound());
    }
}
