package vn.datsan.backend.booking;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import vn.datsan.backend.booking.dto.CreateBookingRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:booking_validation;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(BookingValidationApiTest.TimeConfig.class)
@Transactional
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class BookingValidationApiTest {
    // 10:00 in Vietnam. A fixed server clock makes both inclusive boundaries reproducible.
    private static final Instant NOW = Instant.parse("2030-01-07T03:00:00Z");
    private static final Instant START = NOW.plusSeconds(3 * 3600);
    @TestConfiguration
    static class TimeConfig {
        @Bean @Primary
        Clock validationClock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    private UUID member;
    private UUID owner;
    private UUID venue;
    private UUID court;
    private UUID discount;
    private String code;

    private UUID account() {
        UUID id = UUID.randomUUID();
        String email = id + "@example.org";
        jdbc.update("""
                insert into users(id,full_name,email,normalized_email,status,created_at,updated_at,email_verified_at)
                values(?,'Validation test',?,?,'ACTIVE',?,?,?)
                """, id, email, email, time(NOW), time(NOW), time(NOW));
        jdbc.update("insert into user_roles values(?,'MEMBER')", id);
        return id;
    }

    @BeforeEach
    void setup() {
        member = account();
        owner = account();
        venue = UUID.randomUUID();
        court = UUID.randomUUID();
        UUID sport = UUID.randomUUID();
        jdbc.update("insert into sports values(?,?)", sport, sport.toString());
        jdbc.update("insert into venues(id,owner_account_id,name,address,status,created_at) values(?,?,'Venue','Address','ACTIVE',?)",
                venue, owner, time(NOW));
        jdbc.update("insert into courts(id,venue_id,sport_id,court_name,status,created_at) values(?,?,?,'Court','ACTIVE',?)",
                court, venue, sport, time(NOW));
        for (int day = 1; day <= 7; day++) {
            jdbc.update("insert into court_opening_hours(id,court_id,weekday,opens_at,closes_at) values(?,?,?,'07:00','22:00')",
                    UUID.randomUUID(), court, day);
        }
        jdbc.update("insert into court_price_rules(id,court_id,from_time,to_time,price_per_30min) values(?,?,'07:00','22:00',60000)",
                UUID.randomUUID(), court);
        discount = UUID.randomUUID();
        code = discount.toString();
        jdbc.update("""
                insert into discount_codes(id,venue_id,code,discount_percent,valid_from,valid_until,approval_status)
                values(?,?,?,10,?,?,'APPROVED')
                """, discount, venue, code, time(NOW), time(NOW.plusSeconds(86400)));
        jdbc.update("insert into discount_code_courts values(?,?)", discount, court);
    }

    private CreateBookingRequest request(Instant start, Instant end) {
        return new CreateBookingRequest(court, start, end, code, null);
    }

    private ResultActions send(String endpoint, CreateBookingRequest request) throws Exception {
        return mvc.perform(post("/api/v1/" + endpoint).with(jwt().jwt(j -> j.subject(member.toString())))
                .header("Idempotency-Key", UUID.randomUUID()).contentType("application/json")
                .content(json.writeValueAsString(request)));
    }

    private List<Integer> counts() {
        return List.of(
                jdbc.queryForObject("select count(*) from bookings where member_account_id=?", Integer.class, member),
                jdbc.queryForObject("select count(*) from booking_invoices i join bookings b on b.id=i.booking_id where b.member_account_id=?", Integer.class, member),
                jdbc.queryForObject("select count(*) from booking_status_events e join bookings b on b.id=e.booking_id where b.member_account_id=?", Integer.class, member),
                jdbc.queryForObject("select count(*) from booking_create_requests where member_id=?", Integer.class, member),
                jdbc.queryForObject("select count(*) from bookings where discount_code_id=? and status<>'EXPIRED'", Integer.class, discount));
    }

    private void rejected(CreateBookingRequest request, int status, String code, String field) throws Exception {
        var before = counts();
        for (String endpoint : List.of("booking-quotes", "bookings")) {
            var result = send(endpoint, request).andExpect(status().is(status))
                    .andExpect(jsonPath("$.code").value(field == null ? code : "VALIDATION_FAILED"));
            if (field != null) {
                result.andExpect(jsonPath("$.errors[0].field").value(field))
                        .andExpect(jsonPath("$.errors[0].code").value(code));
            }
            assertEquals(before, counts(), "A rejected request must not create records or consume a discount");
        }
    }

    @ParameterizedTest
    @CsvSource({"10800,60", "10800,240", "2592000,60"})
    void acceptsInclusiveWindowAndDuration(long secondsAhead, int minutes) throws Exception {
        Instant start = NOW.plusSeconds(secondsAhead);
        var request = request(start, start.plusSeconds(minutes * 60L));
        send("booking-quotes", request).andExpect(status().isOk());
        assertEquals(List.of(0,0,0,0,0), counts());
        send("bookings", request).andExpect(status().isCreated())
                .andExpect(jsonPath("$.invoice.totalAmount").value(minutes / 30 * 54000));
        assertEquals(List.of(1,1,1,1,1), counts());
    }

    @ParameterizedTest
    @ValueSource(longs = {9000, 2593800, -3600})
    void rejectsOutsideWindow(long secondsAhead) throws Exception {
        Instant start = NOW.plusSeconds(secondsAhead);
        rejected(request(start, start.plusSeconds(3600)), 400, "BOOKING_WINDOW_INVALID", "startAt");
    }

    @ParameterizedTest
    @CsvSource({"0,1800,endAt", "0,16200,endAt", "0,0,endAt", "0,-3600,endAt", "900,4500,startAt",
            "1,3601,startAt", "0,3601,endAt"})
    void rejectsInvalidDurationOrAlignment(long offset, long endOffset, String field) throws Exception {
        rejected(request(START.plusSeconds(offset), START.plusSeconds(endOffset)), 400, "INVALID_DURATION", field);
    }

    @ParameterizedTest
    @CsvSource({"LOCKED,ACCOUNT_LOCKED", "UNVERIFIED,EMAIL_NOT_VERIFIED", "ADMIN,ACCESS_DENIED"})
    void rejectsIneligibleAccounts(String condition, String expected) throws Exception {
        switch (condition) {
            case "LOCKED" -> jdbc.update("update users set status='LOCKED' where id=?", member);
            case "UNVERIFIED" -> jdbc.update("update users set email_verified_at=null where id=?", member);
            case "ADMIN" -> jdbc.update("update user_roles set role='ADMIN' where user_id=?", member);
        }
        rejected(request(START, START.plusSeconds(3600)), 403, expected, null);
    }

    @Test
    void requiresAuthenticationAndRequiredFields() throws Exception {
        mvc.perform(post("/api/v1/bookings").contentType("application/json").content("{}"))
                .andExpect(status().isUnauthorized());
        send("bookings", new CreateBookingRequest(null, null, null, null, null))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        assertEquals(List.of(0,0,0,0,0), counts());
    }

    @Test
    void blacklistIsScopedToVenueAndCanBeRemoved() throws Exception {
        UUID entry = UUID.randomUUID();
        jdbc.update("insert into blacklist_entries(id,venue_id,member_account_id,reason,blocked_at) values(?,?,?,'Test',?)",
                entry, venue, member, time(NOW));
        rejected(request(START, START.plusSeconds(3600)), 403, "MEMBER_BLACKLISTED", null);
        jdbc.update("update blacklist_entries set unblocked_at=? where id=?", time(NOW), entry);
        send("bookings", request(START, START.plusSeconds(3600))).andExpect(status().isCreated());
    }

    @ParameterizedTest
    @ValueSource(strings = {"court", "venue", "missing"})
    void rejectsUnavailableCourt(String condition) throws Exception {
        switch (condition) {
            case "court" -> jdbc.update("update courts set status='HIDDEN' where id=?", court);
            case "venue" -> jdbc.update("update venues set status='HIDDEN' where id=?", venue);
            case "missing" -> court = UUID.randomUUID();
        }
        rejected(request(START, START.plusSeconds(3600)), condition.equals("missing") ? 404 : 409,
                condition.equals("missing") ? "RESOURCE_NOT_FOUND" : "COURT_UNAVAILABLE", null);
    }

    @ParameterizedTest
    @CsvSource({"06:30,07:30,false", "07:00,08:00,true", "21:00,22:00,true", "21:30,22:30,false"})
    void respectsVietnameseOpeningBoundaries(String from, String to, boolean accepted) throws Exception {
        Instant start = OffsetDateTime.parse("2030-01-08T" + from + ":00+07:00").toInstant();
        Instant end = OffsetDateTime.parse("2030-01-08T" + to + ":00+07:00").toInstant();
        if (accepted) send("bookings", request(start, end)).andExpect(status().isCreated());
        else rejected(request(start, end), 400, "OUTSIDE_OPENING_HOURS", "startAt");
    }

    @ParameterizedTest
    @ValueSource(strings = {"closed", "missing"})
    void rejectsDayWithoutOpeningHours(String condition) throws Exception {
        if (condition.equals("closed")) jdbc.update("update court_opening_hours set is_closed=true where court_id=?", court);
        else jdbc.update("delete from court_opening_hours where court_id=?", court);
        rejected(request(START, START.plusSeconds(3600)), 400, "OUTSIDE_OPENING_HOURS", "startAt");
    }

    @ParameterizedTest
    @ValueSource(strings = {"HOLD", "PAYMENT_GRACE", "PAID", "CONFIRMED", "CANCELLED", "EXPIRED", "REFUNDED"})
    void checksOccupancyByStatus(String state) throws Exception {
        insertBooking(state, START, START.plusSeconds(3600), null);
        var request = request(START.plusSeconds(1800), START.plusSeconds(5400));
        if (List.of("HOLD","PAYMENT_GRACE","PAID","CONFIRMED").contains(state)) {
            rejected(request, 409, "BOOKING_SLOT_TAKEN", null);
        } else send("bookings", request).andExpect(status().isCreated());
    }

    @Test
    void blocksOverlapButAllowsAdjacentBookingsAndBlocks() throws Exception {
        UUID block = UUID.randomUUID();
        jdbc.update("insert into court_blocks(id,court_id,starts_at,ends_at,created_by_account_id) values(?,?,?,?,?)",
                block, court, time(START.plusSeconds(1800)), time(START.plusSeconds(5400)), owner);
        rejected(request(START, START.plusSeconds(3600)), 409, "COURT_UNAVAILABLE", null);
        insertBooking("CONFIRMED", START.plusSeconds(9000), START.plusSeconds(12600), null);
        send("bookings", request(START.plusSeconds(5400), START.plusSeconds(9000))).andExpect(status().isCreated());
    }

    private void insertBooking(String status, Instant start, Instant end, UUID discountId) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into bookings(id,booking_code,court_id,booking_type,member_account_id,created_by_account_id,
                status,starts_at,ends_at,created_at,hold_started_at,grace_deadline,discount_code_id)
                values(?,?,?,'MEMBER_BOOKING',?,?,?,?,?,?,?,?,?)
                """, id, id.toString(), court, member, member, status, time(start), time(end), time(NOW),
                time(NOW), time(NOW.plusSeconds(390)), discountId);
    }

    @ParameterizedTest
    @ValueSource(strings = {"unknown", "pending", "expired", "future", "wrongCourt", "wrongVenue", "used"})
    void rejectsInvalidDiscount(String condition) throws Exception {
        switch (condition) {
            case "unknown" -> code = "UNKNOWN";
            case "pending" -> jdbc.update("update discount_codes set approval_status='PENDING' where id=?", discount);
            case "expired" -> jdbc.update("update discount_codes set valid_until=? where id=?", time(NOW), discount);
            case "future" -> jdbc.update("update discount_codes set valid_from=? where id=?", time(NOW.plusSeconds(1)), discount);
            case "wrongCourt" -> jdbc.update("delete from discount_code_courts where discount_code_id=?", discount);
            case "wrongVenue" -> {
                UUID other = UUID.randomUUID();
                jdbc.update("insert into venues(id,owner_account_id,name,address,status,created_at) values(?,?,'Other','Address','ACTIVE',?)",
                        other, account(), time(NOW));
                jdbc.update("update discount_codes set venue_id=? where id=?", other, discount);
            }
            case "used" -> insertBooking("CANCELLED", START, START.plusSeconds(3600), discount);
        }
        rejected(request(START, START.plusSeconds(3600)), 409, "DISCOUNT_CODE_INVALID", null);
    }

    @ParameterizedTest
    @ValueSource(strings = {"missing", "partial", "ambiguous", "inactive", "wrongDay", "future", "expired"})
    void rejectsUnpricedSlots(String condition) throws Exception {
        switch (condition) {
            case "missing" -> jdbc.update("delete from court_price_rules where court_id=?", court);
            case "partial" -> jdbc.update("update court_price_rules set to_time='13:30' where court_id=?", court);
            case "ambiguous" -> jdbc.update("insert into court_price_rules(id,court_id,from_time,to_time,price_per_30min) values(?,?,'07:00','22:00',70000)", UUID.randomUUID(), court);
            case "inactive" -> jdbc.update("update court_price_rules set is_active=false where court_id=?", court);
            case "wrongDay" -> jdbc.update("update court_price_rules set weekday=2 where court_id=?", court);
            case "future" -> jdbc.update("update court_price_rules set valid_from='2030-01-08' where court_id=?", court);
            case "expired" -> jdbc.update("update court_price_rules set valid_until='2030-01-06' where court_id=?", court);
        }
        rejected(request(START, START.plusSeconds(3600)), 409, "COURT_UNAVAILABLE", null);
    }

    @Test
    void warnsOnConfirmedQuotaButStillAllowsCreation() throws Exception {
        insertBooking("CONFIRMED", START.plusSeconds(3600), START.plusSeconds(7200), null);
        insertBooking("CONFIRMED", START.plusSeconds(7200), START.plusSeconds(10800), null);
        send("booking-quotes", request(START, START.plusSeconds(3600))).andExpect(status().isOk())
                .andExpect(jsonPath("$.quotaWarning").value(true));
        send("bookings", request(START, START.plusSeconds(3600))).andExpect(status().isCreated());
    }

    @Test
    void sumsDifferentRatesAndAllowsBookingWithoutDiscount() throws Exception {
        jdbc.update("update court_price_rules set to_time='13:30' where court_id=?", court);
        jdbc.update("""
                insert into court_price_rules(id,court_id,from_time,to_time,price_per_30min,valid_from,valid_until,weekday)
                values(?,?,'13:30','22:00',90000,'2030-01-07','2030-01-07',1)
                """, UUID.randomUUID(), court);
        code = null;
        var request = request(START, START.plusSeconds(3600));
        send("bookings", request).andExpect(status().isCreated())
                .andExpect(jsonPath("$.invoice.subtotalAmount").value(150000))
                .andExpect(jsonPath("$.invoice.discountAmount").value(0))
                .andExpect(jsonPath("$.invoice.totalAmount").value(150000))
                .andExpect(jsonPath("$.invoice.lines.length()").value(2));
    }

    @Test
    void ownerCanBookAnotherVenueButCannotSelfBookOwnVenue() throws Exception {
        jdbc.update("update user_roles set role='OWNER' where user_id=?", member);
        jdbc.update("update venues set owner_account_id=? where id=?", member, venue);
        rejected(request(START, START.plusSeconds(3600)), 403, "ACCESS_DENIED", null);
        jdbc.update("update venues set owner_account_id=? where id=?", owner, venue);
        send("bookings", request(START, START.plusSeconds(3600))).andExpect(status().isCreated());
    }

    @Test
    void blacklistAtAnotherVenueDoesNotBlockThisVenue() throws Exception {
        UUID other = UUID.randomUUID();
        jdbc.update("insert into venues(id,owner_account_id,name,address,status,created_at) values(?,?,'Other','Address','ACTIVE',?)",
                other, account(), time(NOW));
        jdbc.update("insert into blacklist_entries(id,venue_id,member_account_id,reason,blocked_at) values(?,?,?,'Test',?)",
                UUID.randomUUID(), other, member, time(NOW));
        send("bookings", request(START, START.plusSeconds(3600))).andExpect(status().isCreated());
    }

    @Test
    void createRevalidatesChangesSinceQuote() throws Exception {
        var request = request(START, START.plusSeconds(3600));
        send("booking-quotes", request).andExpect(status().isOk());
        jdbc.update("update courts set status='HIDDEN' where id=?", court);
        rejected(request, 409, "COURT_UNAVAILABLE", null);
    }

    private static OffsetDateTime time(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
