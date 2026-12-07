package vn.datsan.backend.booking;

import java.time.*;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import tools.jackson.databind.ObjectMapper;
import vn.datsan.backend.booking.service.OwnerBookingService;
import vn.datsan.backend.payment.PaymentFixture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static vn.datsan.backend.payment.PaymentFixture.*;

@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:owner_booking;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OwnerBookingApiTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired OwnerBookingService bookings;
    PaymentFixture fixture;
    Place place;
    UUID member;

    @BeforeEach void setup() {
        fixture = new PaymentFixture(jdbc);
        place = fixture.place("Owner");
        member = fixture.user("Player","PLAYER");
    }

    ResultActions action(UUID id,String route,Object body,UUID key) throws Exception {
        var request = post("/api/v1/owner/bookings/"+id+"/"+route).with(as(place.ownerId(),"OWNER"));
        if (key != null) request.header("Idempotency-Key", key);
        if (body != null) request.contentType("application/json").content(json.writeValueAsString(body));
        return mvc.perform(request);
    }

    UUID paid() {
        var id = fixture.memberBooking(place,member,code(),"PAID",Instant.now());
        fixture.paidViaGateway(id,"PAID");
        jdbc.update("update bookings set approval_deadline=? where id=?",utc(Instant.now().plusSeconds(3600)),id);
        return id;
    }

    @Test void guestCreationAndRefundAreReplayableAndOwnerScoped() throws Exception {
        var day = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(2);
        var start = day.atTime(10,0).atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant();
        jdbc.update("insert into court_opening_hours(id,court_id,weekday,opens_at,closes_at) values(?,?,?,'07:00','21:00')",
                UUID.randomUUID(),place.courtId(),day.getDayOfWeek().getValue());
        jdbc.update("insert into court_price_rules(id,court_id,from_time,to_time,price_per_30min) values(?,?,'07:00','21:00',50000)",
                UUID.randomUUID(),place.courtId());
        var body = Map.of("courtId",place.courtId(),"startAt",start,"endAt",start.plusSeconds(3600),"actualReceived",80000,
                "guest",Map.of("fullName","Guest","phone","0901234567","dateOfBirth","1995-01-01"));
        var create = post("/api/v1/owner/guest-bookings").with(as(place.ownerId(),"OWNER"))
                .header("Idempotency-Key",UUID.randomUUID()).contentType("application/json").content(json.writeValueAsString(body));
        var first = mvc.perform(create).andExpect(status().isCreated()).andExpect(jsonPath("$.invoice.totalAmount").value(100000))
                .andExpect(jsonPath("$.guest.fullName").value("Guest")).andReturn().getResponse();
        var id = UUID.fromString(json.readTree(first.getContentAsString()).get("id").asString());
        mvc.perform(create).andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(id.toString()));
        mvc.perform(get("/api/v1/owner/bookings").with(as(place.ownerId(),"OWNER")).param("from",day.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].id").value(id.toString()));
        mvc.perform(get("/api/v1/owner/bookings").with(as(member))).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/owner/bookings/"+id+"/cancellations").with(as(fixture.place("Other").ownerId(),"OWNER"))
                .contentType("application/json").content("{\"reason\":\"Cancel\"}")).andExpect(status().isNotFound());
        var key = UUID.randomUUID();
        action(id,"cancellations",Map.of("reason","Hủy"),key).andExpect(status().isConflict());
        assertThat(fixture.statusOf(id)).isEqualTo("CONFIRMED");
        var cancel = Map.of("reason","Hủy","refund",Map.of("refundedAmount",80000,"refundedAt",Instant.now()));
        for (int attempt=0; attempt<2; attempt++)
            action(id,"cancellations",cancel,key).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REFUNDED")).andExpect(jsonPath("$.refund.amountDue").value(80000));
        assertThat(fixture.count("select count(*) from refunds where booking_id=?",id)).isOne();
    }

    @Test void concurrentApprovalsShareQuotaAndRejectionOpensRefund() throws Exception {
        var first = paid();
        action(first,"approvals",null,null).andExpect(status().isOk());
        var a = paid();
        var b = paid();
        var barrier = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            Callable<Integer> approveA = () -> { barrier.await(5,TimeUnit.SECONDS); return approve(a); };
            var left = pool.submit(approveA);
            var right = pool.submit(() -> { barrier.await(5,TimeUnit.SECONDS); return approve(b); });
            assertThat(java.util.List.of(left.get(15,TimeUnit.SECONDS),right.get(15,TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(200,409);
        }
        var pending = fixture.statusOf(a).equals("PAID") ? a : b;
        action(pending,"rejections",Map.of("reason","Hết suất"),null).andExpect(status().isOk())
                .andExpect(jsonPath("$.refund.reason").value("OWNER_REJECTED"));
        action(first,"cancellations",Map.of("reason","Sân đóng cửa"),null).andExpect(status().isOk())
                .andExpect(jsonPath("$.refund.reason").value("OWNER_CANCELLED"));
    }

    int approve(UUID id) throws Exception {
        return action(id,"approvals",null,null).andReturn().getResponse().getStatus();
    }

    @Test void approvalTimeoutAndResultRules() throws Exception {
        var id = paid();
        jdbc.update("update bookings set approval_deadline=? where id=?",utc(Instant.now().minusSeconds(1)),id);
        action(id,"approvals",null,null).andExpect(status().isConflict());
        bookings.expireApproval(id);
        bookings.expireApproval(id);
        assertThat(fixture.statusOf(id)).isEqualTo("CANCELLED");
        assertThat(fixture.count("select count(*) from refunds where booking_id=? and reason_code='APPROVAL_TIMEOUT'",id)).isOne();
        var guest = fixture.guestBooking(place,code());
        action(guest,"results",Map.of("attendance","ABSENT"),null).andExpect(status().isConflict());
        var end = Instant.now().minusSeconds(60);
        jdbc.update("update bookings set starts_at=?,ends_at=? where id=?",utc(end.minusSeconds(3600)),utc(end),guest);
        action(guest,"results",Map.of("attendance","ABSENT","actualReceived",50000),null).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED")).andExpect(jsonPath("$.actualReceived").value(50000));
        var player = fixture.booking(place,member,code(),"CONFIRMED",end.minusSeconds(7200),end.minusSeconds(3600),end);
        action(player,"results",Map.of("attendance","ABSENT"),null).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NO_SHOW"));
    }
}
