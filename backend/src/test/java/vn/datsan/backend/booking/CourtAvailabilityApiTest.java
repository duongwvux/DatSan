package vn.datsan.backend.booking;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CourtAvailabilityApiTest {
    private static final String URL = "/api/v1/courts/{id}/availability";
    private static final String MONDAY = "2026-12-07";
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    @Test
    void requiresLoginAndValidCourtAndDate() throws Exception {
        UUID id = UUID.randomUUID();
        mvc.perform(get(URL, id).param("date", MONDAY)).andExpect(status().isUnauthorized());
        mvc.perform(get(URL, id).with(jwt())).andExpect(status().isBadRequest());
        mvc.perform(get(URL, id).param("date", "2026-02-30").with(jwt()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_QUERY_PARAMETER"));
        mvc.perform(get(URL, "abc").param("date", MONDAY).with(jwt())).andExpect(status().isBadRequest());
        mvc.perform(get(URL, id).param("date", MONDAY).with(jwt()))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void rendersVietnameseBusinessDayWithHalfOpenIntervals() throws Exception {
        UUID court = UUID.randomUUID(), venue = UUID.randomUUID(), sport = UUID.randomUUID(), owner = UUID.randomUUID();
        jdbc.update("""
                insert into users (id, full_name, email, normalized_email, status, created_at, updated_at)
                values (?, 'Owner', 'slots@example.org', 'slots@example.org', 'ACTIVE', now(), now())
                """, owner);
        jdbc.update("insert into sports (id, name) values (?, 'Test sport')", sport);
        jdbc.update("""
                insert into venues (id, owner_account_id, name, address, status, created_at)
                values (?, ?, 'Test venue', 'Test address', 'ACTIVE', now())
                """, venue, owner);
        jdbc.update("""
                insert into courts (id, venue_id, sport_id, court_name, status, created_at)
                values (?, ?, ?, 'Court', 'ACTIVE', now())
                """, court, venue, sport);
        jdbc.update("""
                insert into court_opening_hours (id, court_id, weekday, opens_at, closes_at)
                values (?, ?, 1, '06:00', '12:00')
                """, UUID.randomUUID(), court);
        // Local bookings start at 06:00, 07:00, 08:00, 09:00 and 10:00 respectively.
        OffsetDateTime start = OffsetDateTime.parse("2026-12-06T23:00:00Z");
        for (String state : new String[]{"HOLD", "PAYMENT_GRACE", "PAID", "CONFIRMED", "CANCELLED"}) {
            jdbc.update("""
                    insert into bookings (id, booking_code, court_id, booking_type, member_account_id,
                        created_by_account_id, status, starts_at, ends_at, created_at)
                    values (?, ?, ?, 'MEMBER_BOOKING', ?, ?, ?, ?, ?, now())
                    """, UUID.randomUUID(), "SLOT-" + state, court, owner, owner, state, start, start.plusSeconds(3600));
            start = start.plusSeconds(3600);
        }
        jdbc.update("""
                insert into court_blocks (id, court_id, starts_at, ends_at, created_by_account_id)
                values (?, ?, ?, ?, ?)
                """, UUID.randomUUID(), court, start.minusSeconds(900), start, owner); // 10:45–11:00

        mvc.perform(get(URL, court).param("date", MONDAY).with(jwt()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.courtId").value(court.toString()))
                .andExpect(jsonPath("$.date").value(MONDAY)).andExpect(jsonPath("$.slotMinutes").value(30))
                .andExpect(jsonPath("$.slots", hasSize(38)))
                .andExpect(jsonPath("$.slots[1].status").value("CLOSED"))
                .andExpect(jsonPath("$.slots[2].startAt").value("2026-12-06T23:00:00Z"))
                .andExpect(jsonPath("$.slots[2].endAt").value("2026-12-06T23:30:00Z"))
                .andExpect(jsonPath("$.slots[2].status").value("HELD"))
                .andExpect(jsonPath("$.slots[4].status").value("HELD"))
                .andExpect(jsonPath("$.slots[6].status").value("BOOKED"))
                .andExpect(jsonPath("$.slots[8].status").value("BOOKED"))
                .andExpect(jsonPath("$.slots[10].status").value("AVAILABLE"))
                .andExpect(jsonPath("$.slots[11].status").value("BLOCKED"))
                .andExpect(jsonPath("$.slots[12].status").value("AVAILABLE"))
                .andExpect(jsonPath("$.slots[14].status").value("CLOSED"));
        mvc.perform(get(URL, court).param("date", "2026-12-08").with(jwt()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.slots[?(@.status != 'CLOSED')]").isEmpty());
        jdbc.update("update courts set status = 'HIDDEN' where id = ?", court);
        mvc.perform(get(URL, court).param("date", MONDAY).with(jwt()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.slots[?(@.status != 'CLOSED')]").isEmpty());
    }
}
