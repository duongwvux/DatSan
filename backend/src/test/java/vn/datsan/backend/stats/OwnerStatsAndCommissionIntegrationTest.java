package vn.datsan.backend.stats;

import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class OwnerStatsAndCommissionIntegrationTest {
    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    @Test
    void statisticsAndCommissionsReflectActualReceiptsAndOccupancy() throws Exception {
        UUID ownerId = UUID.randomUUID();
        UUID memberId = UUID.randomUUID();
        UUID venueId = UUID.randomUUID();
        UUID sportId = UUID.randomUUID();
        UUID courtId = UUID.randomUUID();

        jdbc.update("""
                insert into users (id, account_code, full_name, email, normalized_email, status, created_at, updated_at)
                values (?, 'TKSTOWN', 'Owner Stats', 'stats.owner@datsan.vn', 'stats.owner@datsan.vn', 'ACTIVE', now(), now()),
                       (?, 'TKSTMEM', 'Member Stats', 'stats.member@datsan.vn', 'stats.member@datsan.vn', 'ACTIVE', now(), now())
                """, ownerId, memberId);
        jdbc.update("insert into user_roles (user_id, role) values (?, 'MEMBER'), (?, 'OWNER'), (?, 'MEMBER')",
                ownerId, ownerId, memberId);
        jdbc.update("insert into sports (id, name) values (?, ?)", sportId, "Stats Sport " + sportId);
        jdbc.update("""
                insert into venues (id, owner_account_id, name, address, status, created_at)
                values (?, ?, 'Sân Stats', '1 Hoàng Đạo Thúy', 'ACTIVE', now())
                """, venueId, ownerId);
        jdbc.update("""
                insert into courts (id, venue_id, sport_id, court_name, status, created_at)
                values (?, ?, ?, 'Sân 1', 'ACTIVE', now())
                """, courtId, venueId, sportId);

        // Day 2026-11-10 (Tuesday, weekday=2) open 08:00-12:00 (240 mins), blocked 11:00-12:00 (60 mins) => 180 sellable mins
        LocalDate targetDay = LocalDate.of(2026, 11, 10);
        jdbc.update("""
                insert into court_opening_hours (id, court_id, weekday, opens_at, closes_at, is_closed)
                values (?, ?, 2, '08:00', '12:00', false)
                """, UUID.randomUUID(), courtId);

        Instant blockStart = targetDay.atTime(11, 0).atZone(VN_ZONE).toInstant();
        Instant blockEnd = targetDay.atTime(12, 0).atZone(VN_ZONE).toInstant();
        jdbc.update("""
                insert into court_blocks (id, court_id, starts_at, ends_at, reason, created_by_account_id)
                values (?, ?, ?, ?, 'Bảo trì', ?)
                """, UUID.randomUUID(), courtId, Timestamp.from(blockStart), Timestamp.from(blockEnd), ownerId);

        // 1. Member COMPLETED (08:00-09:00, 60m): invoiced 200k, actualReceived 200k -> commission 60k
        Instant b1Start = targetDay.atTime(8, 0).atZone(VN_ZONE).toInstant();
        UUID b1 = insertBooking(courtId, "DSSTAT1", "MEMBER_BOOKING", memberId, memberId, "COMPLETED",
                b1Start, b1Start.plusSeconds(3600), 200_000);
        jdbc.update("""
                insert into owner_receipts (id, booking_id, recorded_by_account_id, source, amount_received, received_at)
                values (?, ?, ?, 'OWNER_RECORDED', 200000, now())
                """, UUID.randomUUID(), b1, ownerId);

        // 2. Owner-Guest COMPLETED (09:00-09:30, 30m): invoiced 1,000,000, actualReceived 200,000 -> commission 60,000 (AT-UCS-39)
        Instant b2Start = targetDay.atTime(9, 0).atZone(VN_ZONE).toInstant();
        UUID b2 = insertBooking(courtId, "DSSTAT2", "OWNER_GUEST_BOOKING", null, ownerId, "COMPLETED",
                b2Start, b2Start.plusSeconds(1800), 1_000_000);
        jdbc.update("""
                insert into owner_receipts (id, booking_id, recorded_by_account_id, source, amount_received, received_at)
                values (?, ?, ?, 'OWNER_RECORDED', 200000, now())
                """, UUID.randomUUID(), b2, ownerId);

        // 3. HOLD booking (10:00-11:00): NOT counted in revenue, NOT counted in cancellation denominator
        Instant b3Start = targetDay.atTime(10, 0).atZone(VN_ZONE).toInstant();
        insertBooking(courtId, "DSSTAT3", "MEMBER_BOOKING", memberId, memberId, "HOLD",
                b3Start, b3Start.plusSeconds(3600), 150_000);

        // 4. REFUNDED booking (10:00-11:00): counted in cancelledCount and refundedAmount
        UUID b4 = insertBooking(courtId, "DSSTAT4", "MEMBER_BOOKING", memberId, memberId, "REFUNDED",
                b3Start, b3Start.plusSeconds(3600), 150_000);
        jdbc.update("""
                insert into refunds (id, booking_id, reason_code, amount_due, amount_refunded, status, created_at)
                values (?, ?, 'MEMBER_CANCELLED', 150000, 150000, 'COMPLETED', now())
                """, UUID.randomUUID(), b4);

        // Statistics on 2026-11-10:
        // usedMinutes = 90 / 180 = 0.5, totalInvoiced = 1,200,000, actualReceived = 400,000, commissionDue = 120,000
        // nonHoldCount = 3 (b1, b2, b4), cancelledCount = 1 => cancellationRate = 1/3
        mvc.perform(get("/api/v1/owner/statistics")
                        .with(asOwner(ownerId))
                        .param("from", "2026-11-10")
                        .param("to", "2026-11-10")
                        .param("granularity", "DAY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalInvoiced").value(1_200_000))
                .andExpect(jsonPath("$.actualReceived").value(400_000))
                .andExpect(jsonPath("$.refundedAmount").value(150_000))
                .andExpect(jsonPath("$.commissionDue").value(120_000))
                .andExpect(jsonPath("$.bookingCount").value(2))
                .andExpect(jsonPath("$.cancelledCount").value(1))
                .andExpect(jsonPath("$.occupancyRate").value(closeTo(0.5, 0.001)))
                .andExpect(jsonPath("$.cancellationRate").value(closeTo(1.0 / 3.0, 0.001)))
                .andExpect(jsonPath("$.series", hasSize(1)));

        mvc.perform(get("/api/v1/owner/commissions")
                        .with(asOwner(ownerId))
                        .param("month", "2026-11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.month").value("2026-11"))
                .andExpect(jsonPath("$.totalReceived").value(400_000))
                .andExpect(jsonPath("$.totalCommission").value(120_000))
                .andExpect(jsonPath("$.lines", hasSize(2)));

        // Statements and remittance
        UUID statementId = UUID.randomUUID();
        jdbc.update("""
                insert into commission_statements
                    (id, venue_id, period_month, total_received, commission_rate, commission_amount, status, issued_at, due_at)
                values (?, ?, '2026-11-01', 400000, 0.3000, 120000, 'ISSUED', now(), now())
                """, statementId, venueId);

        mvc.perform(get("/api/v1/owner/commission-statements").with(asOwner(ownerId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].month").value("2026-11"))
                .andExpect(jsonPath("$.items[0].status").value("ISSUED"));

        mvc.perform(post("/api/v1/owner/commission-statements/{id}/remittances", statementId)
                        .with(asOwner(ownerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 120000,
                                  "remittedAt": "2026-12-01T10:00:00Z",
                                  "transferReference": "FT26335001"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REMITTED"))
                .andExpect(jsonPath("$.remittance.transferReference").value("FT26335001"));

        // Second remit fails with 409
        mvc.perform(post("/api/v1/owner/commission-statements/{id}/remittances", statementId)
                        .with(asOwner(ownerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 120000,
                                  "remittedAt": "2026-12-01T10:00:00Z",
                                  "transferReference": "FT26335002"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STATEMENT_INVALID_STATE"));
    }

    private UUID insertBooking(
            UUID courtId,
            String code,
            String type,
            UUID memberId,
            UUID createdBy,
            String status,
            Instant startsAt,
            Instant endsAt,
            long invoiceTotal
    ) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into bookings (id, booking_code, court_id, booking_type, member_account_id,
                    created_by_account_id, status, starts_at, ends_at, created_at)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, now())
                """, id, code, courtId, type, memberId, createdBy, status,
                Timestamp.from(startsAt), Timestamp.from(endsAt));
        jdbc.update("""
                insert into booking_invoices (id, booking_id, subtotal, discount_amount, total_amount, currency, pricing_snapshot, issued_at)
                values (?, ?, ?, 0, ?, 'VND', '{}', now())
                """, UUID.randomUUID(), id, invoiceTotal, invoiceTotal);
        return id;
    }

    private static RequestPostProcessor asOwner(UUID userId) {
        return jwt().jwt(t -> t.subject(userId.toString()))
                .authorities(
                        new SimpleGrantedAuthority("ROLE_MEMBER"),
                        new SimpleGrantedAuthority("ROLE_OWNER")
                );
    }
}
