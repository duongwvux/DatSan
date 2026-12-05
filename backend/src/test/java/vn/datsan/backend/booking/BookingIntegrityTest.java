package vn.datsan.backend.booking;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.datsan.backend.booking.dto.CreateBookingRequest;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

// Intentionally no test transaction: assertions run after HTTP transactions commit or roll back.
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BookingIntegrityTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    protected UUID member, owner, court, venue, sport;
    protected Instant start;
    private BigDecimal rate;
    private static final AtomicLong RATES = new AtomicLong(System.currentTimeMillis());
    record Response(int status, JsonNode body) {}

    UUID account() {
        UUID id = UUID.randomUUID();
        String email = id + "@integrity.test";
        jdbc.update("""
                insert into users(id,full_name,email,normalized_email,status,created_at,updated_at,email_verified_at)
                values(?,'Test',?,?,'ACTIVE',now(),now(),now())
                """, id,email,email);
        jdbc.update("insert into user_roles values(?,'PLAYER')", id);
        return id;
    }

    @BeforeEach
    void setup() {
        member = account();
        owner = account();
        venue = UUID.randomUUID();
        sport = UUID.randomUUID();
        rate = BigDecimal.valueOf(RATES.incrementAndGet());
        start = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(2).atTime(12,0)
                .atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant();
        jdbc.update("insert into sports values(?,?)",sport,sport.toString());
        jdbc.update("insert into venues(id,owner_account_id,name,address,status,created_at) values(?,?,'Venue','Address','ACTIVE',now())",
                venue,owner);
        court = newCourt();
    }

    UUID newCourt() {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into courts(id,venue_id,sport_id,court_name,status,created_at) values(?,?,?,?,'ACTIVE',now())",
                id,venue,sport,id.toString());
        jdbc.update("insert into court_opening_hours(id,court_id,weekday,opens_at,closes_at) values(?,?,?,'06:00','23:00')",
                UUID.randomUUID(),id,start.atZone(ZoneId.of("Asia/Ho_Chi_Minh")).getDayOfWeek().getValue());
        jdbc.update("insert into court_price_rules(id,court_id,from_time,to_time,price_per_30min) values(?,?,'06:00','23:00',?)",
                UUID.randomUUID(),id,rate);
        return id;
    }

    CreateBookingRequest request(UUID courtId, long from, long to) {
        return new CreateBookingRequest(courtId,start.plusSeconds(from),start.plusSeconds(to),null,null);
    }

    Response create(UUID user, UUID key, CreateBookingRequest request) throws Exception {
        var response = mvc.perform(post("/api/v1/bookings").with(jwt().jwt(j -> j.subject(user.toString())))
                .header("Idempotency-Key",key).contentType("application/json")
                .content(json.writeValueAsString(request))).andReturn().getResponse();
        return new Response(response.getStatus(),json.readTree(response.getContentAsString()));
    }

    private List<Integer> counts() {
        return List.of(jdbc.queryForObject("select count(*) from bookings where member_account_id=?",Integer.class,member),
                jdbc.queryForObject("select count(*) from booking_invoices i join bookings b on b.id=i.booking_id where b.member_account_id=?",Integer.class,member),
                jdbc.queryForObject("select count(*) from booking_status_events e join bookings b on b.id=e.booking_id where b.member_account_id=?",Integer.class,member),
                jdbc.queryForObject("select count(*) from booking_create_requests where member_id=?",Integer.class,member));
    }

    @ParameterizedTest
    @ValueSource(strings={"booking_invoices","booking_status_events","booking_create_requests"})
    void rollsBackEveryWriteAndCanRetrySameKey(String table) throws Exception {
        String constraint = "test_failure_" + UUID.randomUUID().toString().replace("-","");
        String guard = switch (table) {
            case "booking_invoices" -> "total_amount <> " + rate.multiply(BigDecimal.TWO).toPlainString();
            case "booking_status_events" -> "changed_by_account_id <> '" + member + "'";
            default -> "member_id <> '" + member + "'";
        };
        UUID key = UUID.randomUUID();
        var request = request(court,0,3600);
        jdbc.execute("alter table " + table + " add constraint " + constraint + " check (" + guard + ")");
        try {
            assertEquals(500,create(member,key,request).status());
            assertEquals(List.of(0,0,0,0),counts());
        } finally {
            jdbc.execute("alter table " + table + " drop constraint " + constraint);
        }
        var success = create(member,key,request);
        assertEquals(201,success.status(),success.body().toString());
        assertEquals(List.of(1,1,1,1),counts());
        jdbc.update("update court_price_rules set price_per_30min=999999 where court_id=?",court);
        assertEquals(success.body(),create(member,key,request).body());
        assertEquals(0, rate.multiply(BigDecimal.TWO).compareTo(jdbc.queryForObject("""
                select i.total_amount from booking_invoices i join bookings b on b.id=i.booking_id where b.member_account_id=?
                """,BigDecimal.class,member)));
        assertEquals(List.of(1,1,1,1),counts());
    }

    private List<Response> race(List<Callable<Response>> calls) throws Exception {
        CyclicBarrier barrier = new CyclicBarrier(calls.size());
        try (var executor = Executors.newFixedThreadPool(calls.size())) {
            var futures = new ArrayList<Future<Response>>();
            for (var call : calls) futures.add(executor.submit(() -> {
                barrier.await(10,TimeUnit.SECONDS);
                return call.call();
            }));
            var results = new ArrayList<Response>();
            for (var future : futures) results.add(future.get(30,TimeUnit.SECONDS));
            return results;
        }
    }

    @Test
    void twentyConcurrentRequestsProduceExactlyOneBooking() throws Exception {
        var calls = new ArrayList<Callable<Response>>();
        for (int i=0;i<20;i++) {
            UUID user = account();
            calls.add(() -> create(user,UUID.randomUUID(),request(court,0,3600)));
        }
        var results = race(calls);
        assertEquals(1,results.stream().filter(r -> r.status()==201).count());
        for (var result : results) {
            if (result.status()!=201) {
                assertEquals(409,result.status(),result.body().toString());
                assertEquals("BOOKING_SLOT_TAKEN",result.body().get("code").asString());
            }
        }
        assertEquals(1,jdbc.queryForObject("select count(*) from bookings where court_id=?",Integer.class,court));
    }

    @ParameterizedTest
    @ValueSource(strings={"same","overlap","contains","adjacent","differentCourt"})
    void concurrentIntervalsRespectCourtAndHalfOpenBoundaries(String kind) throws Exception {
        UUID secondCourt = kind.equals("differentCourt") ? newCourt() : court;
        long from = switch(kind) { case "overlap" -> 1800; case "contains" -> -1800; case "adjacent" -> 3600; default -> 0; };
        long to = kind.equals("contains") ? 5400 : from+3600;
        UUID other = account();
        var results = race(List.of(
                () -> create(member,UUID.randomUUID(),request(court,0,3600)),
                () -> create(other,UUID.randomUUID(),request(secondCourt,from,to))));
        int expected = List.of("adjacent","differentCourt").contains(kind) ? 2 : 1;
        assertEquals(expected,results.stream().filter(r -> r.status()==201).count(),results.toString());
        for (var result : results) assertTrue(result.status()==201 || result.status()==409,result.toString());
    }

    @Test
    void concurrentRetriesReturnOneIdentity() throws Exception {
        UUID key = UUID.randomUUID();
        var request = request(court,0,3600);
        var results = race(List.of(() -> create(member,key,request), () -> create(member,key,request)));
        for (var result : results) {
            if (result.status()==409) assertEquals("REQUEST_IN_PROGRESS",result.body().get("code").asString());
            else assertEquals(201,result.status(),result.toString());
        }
        var replay = create(member,key,request);
        assertEquals(201,replay.status());
        for (var result : results) if (result.status()==201) assertEquals(replay.body(),result.body());
        assertEquals(List.of(1,1,1,1),counts());
    }

    @Test
    void oneDiscountCannotBeConsumedByConcurrentBookingsOnDifferentCourts() throws Exception {
        UUID secondCourt = newCourt();
        UUID other = account();
        UUID discount = UUID.randomUUID();
        String code = discount.toString();
        var now = OffsetDateTime.now(ZoneOffset.UTC);
        jdbc.update("""
                insert into discount_codes(id,venue_id,code,discount_percent,valid_from,valid_until,approval_status)
                values(?,?,?,10,?,?,'APPROVED')
                """,discount,venue,code,now.minusDays(1),now.plusDays(1));
        jdbc.update("insert into discount_code_courts values(?,?)",discount,court);
        jdbc.update("insert into discount_code_courts values(?,?)",discount,secondCourt);
        var first = new CreateBookingRequest(court,start,start.plusSeconds(3600),code,null);
        var second = new CreateBookingRequest(secondCourt,start,start.plusSeconds(3600),code,null);
        var results = race(List.of(() -> create(member,UUID.randomUUID(),first),
                () -> create(other,UUID.randomUUID(),second)));
        assertEquals(1,results.stream().filter(r -> r.status()==201).count(),results.toString());
        for (var result : results) if (result.status()!=201) {
            assertEquals(409,result.status(),result.toString());
            assertEquals("DISCOUNT_CODE_INVALID",result.body().get("code").asString());
        }
        assertEquals(1,jdbc.queryForObject("select count(*) from bookings where discount_code_id=?",Integer.class,discount));
    }
}
