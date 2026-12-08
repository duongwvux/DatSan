package vn.datsan.backend.booking;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import vn.datsan.backend.payment.PaymentFixture;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static vn.datsan.backend.payment.PaymentFixture.*;

@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:member_history;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MemberBookingHistoryApiTest {
    private static final Instant NOW = Instant.parse("2030-01-07T03:00:00Z");
    private static final String BOOKINGS = "/api/v1/bookings";

    @TestConfiguration
    static class TimeConfig {
        @Bean @Primary Clock historyClock() { return Clock.fixed(NOW, ZoneOffset.UTC); }
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    PaymentFixture fixture;
    Place place;
    UUID member;

    @BeforeEach void setup() {
        fixture = new PaymentFixture(jdbc);
        place = fixture.place("Owner");
        member = fixture.user("Member", "MEMBER");
    }

    @Test void groupsUseEndTimeAndExpiryAndOnlyIncludeTheCurrentMembersBookings() throws Exception {
        var played = fixture.booking(place, member, code(), "CONFIRMED", NOW.minusSeconds(7200), NOW.minusSeconds(3600), NOW);
        var expired = fixture.memberBooking(place, member, code(), "HOLD", NOW.minusSeconds(390));
        var upcoming = fixture.memberBooking(place, member, code(), "HOLD", NOW);
        var other = fixture.memberBooking(place, fixture.user("Other","MEMBER"), code(), "HOLD", NOW);
        mvc.perform(get(BOOKINGS).with(as(member)).param("group","upcoming").param("size","1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(upcoming.toString()));
        mvc.perform(get(BOOKINGS).with(as(member)).param("group","played"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].id").value(played.toString()));
        mvc.perform(get(BOOKINGS).with(as(member)).param("group","cancelled"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].id").value(expired.toString()))
                .andExpect(jsonPath("$.items[0].status").value("EXPIRED"));
        mvc.perform(get(BOOKINGS + "/{id}", other).with(as(member))).andExpect(status().isNotFound());
        mvc.perform(post(BOOKINGS + "/{id}/cancellations", other).with(as(member))).andExpect(status().isNotFound());
    }

    @Test void bookingDetailAndHistoryExposeTheReviewCreatedThroughTv1Api() throws Exception {
        var id = fixture.booking(place, member, code(), "COMPLETED", NOW.minusSeconds(86400),
                NOW.minusSeconds(7200), NOW.minusSeconds(3600));
        mvc.perform(get(BOOKINGS + "/{id}", id).with(as(member)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.review").isEmpty());
        mvc.perform(post(BOOKINGS + "/{id}/reviews", id).with(as(member))
                        .contentType("application/json").content("{\"rating\":5,\"content\":\"San rat tot\"}"))
                .andExpect(status().isCreated());
        mvc.perform(get(BOOKINGS + "/{id}", id).with(as(member)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.review.id").isNotEmpty())
                .andExpect(jsonPath("$.review.rating").value(5))
                .andExpect(jsonPath("$.review.content").value("San rat tot"))
                .andExpect(jsonPath("$.review.editableUntil").value(NOW.plus(Duration.ofDays(7)).toString()));
        mvc.perform(get(BOOKINGS).with(as(member)).param("group", "played"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].review.rating").value(5));
    }

    @Test void cancelDuringGraceRecordsHistoryWithoutARefund() throws Exception {
        var id = fixture.memberBooking(place, member, code(), "HOLD", NOW.minusSeconds(310));
        mvc.perform(post(BOOKINGS + "/{id}/cancellations", id).with(as(member)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.refund").isEmpty());
        mvc.perform(get(BOOKINGS + "/{id}", id).with(as(member)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statusHistory[0].status").value("PAYMENT_GRACE"))
                .andExpect(jsonPath("$.statusHistory[1].status").value("CANCELLED"));
    }

    @Test void paidCancellationAcceptsTheExactCutoffAndReturnsThePersistedRefund() throws Exception {
        var start = NOW.plus(Duration.ofHours(12));
        var id = fixture.booking(place, member, code(), "PAID", NOW, start, start.plusSeconds(3600));
        fixture.paidViaGateway(id, "PAID");
        mvc.perform(post(BOOKINGS + "/{id}/cancellations", id).with(as(member))
                        .contentType("application/json").content("{\"reason\":\"Bận việc\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.cancelReason").value("Bận việc"))
                .andExpect(jsonPath("$.refund.reason").value("MEMBER_CANCELLED"))
                .andExpect(jsonPath("$.refund.amountDue").value(TOTAL))
                .andExpect(jsonPath("$.refund.dueAt").value(NOW.plus(Duration.ofDays(1)).toString()));
        mvc.perform(post(BOOKINGS + "/{id}/cancellations", id).with(as(member))).andExpect(status().isConflict());
        var late = fixture.booking(place, member, code(), "CONFIRMED", NOW, start.minusSeconds(1), start.plusSeconds(3600));
        mvc.perform(post(BOOKINGS + "/{id}/cancellations", late).with(as(member)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("BOOKING_CANCELLATION_WINDOW_CLOSED"));
    }
}
