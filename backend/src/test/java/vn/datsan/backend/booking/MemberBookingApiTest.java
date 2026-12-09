package vn.datsan.backend.booking;

import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import tools.jackson.databind.ObjectMapper;
import vn.datsan.backend.booking.dto.CreateBookingRequest;
import vn.datsan.backend.booking.service.BookingHoldExpiry;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MemberBookingApiTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired BookingHoldExpiry expiry;

    private UUID account() {
        var id = UUID.randomUUID();
        String email = id + "@example.org";
        jdbc.update("""
                insert into users(id,full_name,email,normalized_email,status,created_at,updated_at,email_verified_at)
                values(?,'Test',?,?,'ACTIVE',now(),now(),now())
                """,id,email,email);
        jdbc.update("insert into user_roles values(?,'MEMBER')",id);
        return id;
    }

    ResultActions submit(String path, UUID member, UUID key, CreateBookingRequest req) throws Exception {
        return mvc.perform(post("/api/v1/" + path).with(jwt().jwt(j -> j.subject(member.toString())))
                .header("Idempotency-Key",key).contentType("application/json").content(json.writeValueAsString(req)));
    }

    private record Fixture(UUID venue, UUID court, Instant start) {}

    private Fixture fixture() {
        var owner = account();
        var venue = UUID.randomUUID();
        var court = UUID.randomUUID();
        var sport = UUID.randomUUID();
        jdbc.update("insert into sports values(?,?)",sport,sport.toString());
        jdbc.update("insert into venues(id,owner_account_id,name,address,status,created_at) values(?,?,'Venue','Address','ACTIVE',now())",venue,owner);
        jdbc.update("insert into courts(id,venue_id,sport_id,court_name,status,created_at) values(?,?,?,'Court','ACTIVE',now())",court,venue,sport);
        var local = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(2).atTime(15,0);
        Instant start = local.atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant();
        jdbc.update("insert into court_opening_hours(id,court_id,weekday,opens_at,closes_at) values(?,?,?,'07:00','22:00')",
                UUID.randomUUID(),court,local.getDayOfWeek().getValue());
        jdbc.update("insert into court_price_rules(id,court_id,from_time,to_time,price_per_30min) values(?,?,'07:00','22:00',60000)",
                UUID.randomUUID(),court);
        return new Fixture(venue, court, start);
    }

    @Test
    void overlappingRequestsCreateOneInvoiceAndRetryReplaysOriginalResult() throws Exception {
        var fixture = fixture();
        var members = List.of(account(),account());
        var court = fixture.court();
        var start = fixture.start();
        var keys = List.of(UUID.randomUUID(),UUID.randomUUID());
        var requests = List.of(new CreateBookingRequest(court,start,start.plusSeconds(3600),null,null),
                new CreateBookingRequest(court,start.plusSeconds(1800),start.plusSeconds(5400),null,null));
        submit("booking-quotes",members.getFirst(),keys.getFirst(),requests.getFirst())
                .andExpect(status().isOk()).andExpect(jsonPath("$.invoice.totalAmount").value(120000));
        var gate = new CyclicBarrier(2);
        var results = new ArrayList<Future<MvcResult>>();
        try (var pool = Executors.newFixedThreadPool(2)) {
            for (int index = 0; index < 2; index++) {
                final int i = index;
                results.add(pool.submit(() -> {
                    gate.await(5,TimeUnit.SECONDS);
                    return submit("bookings",members.get(i),keys.get(i),requests.get(i)).andReturn();
                }));
            }
            var first = results.getFirst().get(15,TimeUnit.SECONDS).getResponse();
            int winner = first.getStatus()==201 ? 0 : 1;
            var success = results.get(winner).get().getResponse();
            var conflict = results.get(1-winner).get().getResponse();
            assertEquals(201,success.getStatus(),success.getContentAsString());
            assertEquals(409,conflict.getStatus(),conflict.getContentAsString());
            assertEquals("BOOKING_SLOT_TAKEN",json.readTree(conflict.getContentAsString()).get("code").asString());
            var original = json.readTree(success.getContentAsString());
            assertEquals("HOLD",original.get("status").asString());
            Instant created = Instant.parse(original.get("createdAt").asString());
            assertEquals(created.plusSeconds(300), Instant.parse(original.get("holdExpiresAt").asString()));
            assertEquals(created.plusSeconds(390), Instant.parse(original.get("graceExpiresAt").asString()));
            var replay = submit("bookings",members.get(winner),keys.get(winner),requests.get(winner))
                    .andExpect(status().isCreated()).andReturn().getResponse();
            assertEquals(original,json.readTree(replay.getContentAsString()));
            submit("bookings",members.get(winner),keys.get(winner),requests.get(1-winner))
                    .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));
            assertEquals(1,jdbc.queryForObject("""
                    select count(*) from bookings b join booking_invoices i on i.booking_id=b.id
                    join booking_status_events e on e.booking_id=b.id where b.court_id=?
                    """,Integer.class,court));
        }
    }

    @Test
    void graceOccupiesCourtUntilDeadlineAndPaidIsNeverExpired() throws Exception {
        var f = fixture();
        var member = account();
        var req = new CreateBookingRequest(f.court(), f.start(), f.start().plusSeconds(3600), null, null);
        var response = submit("bookings", member, UUID.randomUUID(), req).andExpect(status().isCreated())
                .andReturn().getResponse();
        var id = UUID.fromString(json.readTree(response.getContentAsString()).get("id").asString());
        // Use the stored timestamp so the assertions include the database's microsecond precision.
        var created = jdbc.queryForObject("select hold_started_at from bookings where id=?", OffsetDateTime.class, id).toInstant();
        expiry.refreshCourt(f.court(), null, created.plusSeconds(300).minusMillis(1));
        assertEquals("HOLD", state(id));
        expiry.refreshCourt(f.court(), null, created.plusSeconds(300));
        assertEquals("PAYMENT_GRACE", state(id));
        expiry.refreshCourt(f.court(), null, created.plusSeconds(390).minusMillis(1));
        assertEquals("PAYMENT_GRACE", state(id));
        submit("bookings", member, UUID.randomUUID(), req).andExpect(status().isConflict());
        expiry.refreshCourt(f.court(), null, created.plusSeconds(390));
        expiry.refreshCourt(f.court(), null, created.plusSeconds(391));
        assertEquals("EXPIRED", state(id));
        assertEquals(3, jdbc.queryForObject("select count(*) from booking_status_events where booking_id=?", Integer.class, id));
        var second = submit("bookings", member, UUID.randomUUID(), req).andExpect(status().isCreated()).andReturn().getResponse();
        var paid = UUID.fromString(json.readTree(second.getContentAsString()).get("id").asString());
        jdbc.update("update bookings set status='PAID' where id=?", paid);
        expiry.refreshCourt(f.court(), null, created.plusSeconds(900));
        assertEquals("PAID", state(paid));
    }

    @Test
    void createCanReuseSlotAndDiscountWhenSweepIsLate() throws Exception {
        var f = fixture();
        var discount = UUID.randomUUID();
        String code = discount.toString();
        var now = OffsetDateTime.now(ZoneOffset.UTC);
        jdbc.update("""
                insert into discount_codes(id,venue_id,code,discount_percent,valid_from,valid_until,approval_status)
                values(?,?,?,10,?,?,'APPROVED')
                """, discount, f.venue(), code, now.minusDays(1), now.plusDays(1));
        jdbc.update("insert into discount_code_courts values(?,?)", discount, f.court());
        var req = new CreateBookingRequest(f.court(), f.start(), f.start().plusSeconds(3600), code, null);
        var member = account();
        var original = submit("bookings", member, UUID.randomUUID(), req).andExpect(status().isCreated())
                .andReturn().getResponse();
        var id = UUID.fromString(json.readTree(original.getContentAsString()).get("id").asString());
        jdbc.update("update bookings set hold_started_at=?, grace_deadline=? where id=?", now.minusMinutes(10), now.minusMinutes(3), id);
        submit("bookings", member, UUID.randomUUID(), req).andExpect(status().isCreated())
                .andExpect(jsonPath("$.invoice.discountAmount").value(12000));
        assertEquals("EXPIRED", state(id));
    }

    private String state(UUID bookingId) {
        return jdbc.queryForObject("select status from bookings where id=?", String.class, bookingId);
    }
}
