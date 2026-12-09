package vn.datsan.backend.venue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

import vn.datsan.backend.venue.entity.PriceRuleKind;
import vn.datsan.backend.venue.service.BlacklistService;
import vn.datsan.backend.venue.service.PriceRuleService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class VenueAndPricingIntegrationTest {
    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired PriceRuleService priceRuleService;
    @Autowired BlacklistService blacklistService;

    @Test
    void ownerCanManageVenuePayoutAccountCourtsAndOpeningHours() throws Exception {
        UUID ownerId = insertUser("Chủ Sân A", "owner.a@datsan.vn", "TKOWNER1", "MEMBER", "OWNER");
        UUID otherOwnerId = insertUser("Chủ Sân B", "owner.b@datsan.vn", "TKOWNER2", "MEMBER", "OWNER");
        UUID venueId = insertVenue(ownerId, "Cụm sân Thành Công", "12 Nguyễn Chí Thanh");
        insertVenue(otherOwnerId, "Cụm sân Khác", "99 Cầu Giấy");
        UUID sportId = insertSport("Cầu lông " + UUID.randomUUID());

        mvc.perform(get("/api/v1/owner/venue").with(asOwner(ownerId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Cụm sân Thành Công"))
                .andExpect(jsonPath("$.payoutAccount").doesNotExist());

        mvc.perform(patch("/api/v1/owner/venue")
                        .with(asOwner(ownerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Sân Thành Công Mới",
                                  "district": "Ba Đình",
                                  "location": {"lat": 21.0227, "lng": 105.8142},
                                  "amenities": ["Bãi đỗ xe", "Đèn LED", "Bãi đỗ xe"]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Sân Thành Công Mới"))
                .andExpect(jsonPath("$.district").value("Ba Đình"))
                .andExpect(jsonPath("$.amenities", hasSize(2)));

        mvc.perform(put("/api/v1/owner/venue/payout-account")
                        .with(asOwner(ownerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "bankName": "MB Bank",
                                  "accountNumber": "0987654321",
                                  "accountHolder": "Nguyen Van A"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payoutAccount.bankName").value("MB Bank"))
                .andExpect(jsonPath("$.payoutAccount.accountNumberMasked").value("•••• 4321"))
                .andExpect(jsonPath("$.payoutAccount.accountHolder").value("NGUYEN VAN A"));

        // Create court
        MvcResult courtResult = mvc.perform(post("/api/v1/owner/venue/courts")
                        .with(asOwner(ownerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Sân 1", "sportId": "%s"}
                                """.formatted(sportId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Sân 1"))
                .andExpect(jsonPath("$.hidden").value(false))
                .andExpect(jsonPath("$.openingHours", hasSize(7)))
                .andReturn();

        String courtId = JsonPath.read(courtResult.getResponse().getContentAsString(), "$.id");

        // Duplicate court name in same venue -> 409
        mvc.perform(post("/api/v1/owner/venue/courts")
                        .with(asOwner(ownerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Sân 1", "sportId": "%s"}
                                """.formatted(sportId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COURT_NAME_EXISTS"));

        // Other owner cannot update this court -> 404
        mvc.perform(patch("/api/v1/owner/courts/{id}", courtId)
                        .with(asOwner(otherOwnerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"hidden": true}
                                """))
                .andExpect(status().isNotFound());

        // Hide court & update opening hours
        mvc.perform(patch("/api/v1/owner/courts/{id}", courtId)
                        .with(asOwner(ownerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"hidden": true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hidden").value(true));

        mvc.perform(put("/api/v1/owner/courts/{id}/opening-hours", courtId)
                        .with(asOwner(ownerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "openingHours": [
                                    {"dayOfWeek": 1, "openTime": "07:00", "closeTime": "22:00", "closed": false},
                                    {"dayOfWeek": 2, "openTime": "07:00", "closeTime": "22:00", "closed": false},
                                    {"dayOfWeek": 3, "openTime": "07:00", "closeTime": "22:00", "closed": false},
                                    {"dayOfWeek": 4, "openTime": "07:00", "closeTime": "22:00", "closed": false},
                                    {"dayOfWeek": 5, "openTime": "07:00", "closeTime": "22:00", "closed": false},
                                    {"dayOfWeek": 6, "openTime": "08:00", "closeTime": "23:00", "closed": false},
                                    {"dayOfWeek": 7, "openTime": "08:00", "closeTime": "23:00", "closed": true}
                                  ]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openingHours[0].openTime").value("07:00"))
                .andExpect(jsonPath("$.openingHours[6].closed").value(true));
    }

    @Test
    void priceRulesEnforceOverlapAndCalculateByPriorityQ10() throws Exception {
        UUID ownerId = insertUser("Chủ Sân Giá", "owner.price@datsan.vn", "TKPRICE1", "MEMBER", "OWNER");
        UUID venueId = insertVenue(ownerId, "Cụm Giá", "10 Láng Hạ");
        UUID sportId = insertSport("Pickleball " + UUID.randomUUID());
        UUID courtId = insertCourt(venueId, sportId, "Sân P1");

        // Default 05:00-18:00: 80,000/h, 18:00-24:00: 120,000/h
        mvc.perform(post("/api/v1/owner/courts/{id}/price-rules", courtId)
                        .with(asOwner(ownerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"kind":"DEFAULT","startTime":"05:00","endTime":"18:00","pricePerHour":80000}
                                """))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/v1/owner/courts/{id}/price-rules", courtId)
                        .with(asOwner(ownerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"kind":"DEFAULT","startTime":"18:00","endTime":"24:00","pricePerHour":120000}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.endTime").value("24:00"));

        // Overlap within DEFAULT -> 409 PRICE_RULE_CONFLICT
        mvc.perform(post("/api/v1/owner/courts/{id}/price-rules", courtId)
                        .with(asOwner(ownerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"kind":"DEFAULT","startTime":"17:00","endTime":"19:00","pricePerHour":100000}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PRICE_RULE_CONFLICT"));

        // WEEKDAY (Mon=1) 17:00-20:00: 140,000/h overrides DEFAULT
        mvc.perform(post("/api/v1/owner/courts/{id}/price-rules", courtId)
                        .with(asOwner(ownerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"kind":"WEEKDAY","daysOfWeek":[1],"startTime":"17:00","endTime":"20:00","pricePerHour":140000}
                                """))
                .andExpect(status().isCreated());

        // HOLIDAY 2026-12-14 (also Monday) 18:00-21:00: 200,000/h overrides WEEKDAY
        MvcResult holidayResult = mvc.perform(post("/api/v1/owner/courts/{id}/price-rules", courtId)
                        .with(asOwner(ownerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"kind":"HOLIDAY","date":"2026-12-14","startTime":"18:00","endTime":"21:00","pricePerHour":200000}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String holidayRuleId = JsonPath.read(holidayResult.getResponse().getContentAsString(), "$.id");

        // Tuesday 2026-12-08 17:30-18:30 -> 30m @ 80k (40k) + 30m @ 120k (60k) = 100,000 VND
        Instant tueStart = LocalDate.of(2026, 12, 8).atTime(17, 30).atZone(VN_ZONE).toInstant();
        PriceRuleService.PriceQuote tueQuote = priceRuleService.calculatePrice(courtId, tueStart, tueStart.plusSeconds(3600));
        assertThat(tueQuote.subtotalVnd()).isEqualTo(100_000L);

        // Monday 2026-12-14 (Holiday) 17:30-18:30 -> 30m WEEKDAY @ 140k (70k) + 30m HOLIDAY @ 200k (100k) = 170,000 VND
        Instant holStart = LocalDate.of(2026, 12, 14).atTime(17, 30).atZone(VN_ZONE).toInstant();
        PriceRuleService.PriceQuote holQuote = priceRuleService.calculatePrice(courtId, holStart, holStart.plusSeconds(3600));
        assertThat(holQuote.subtotalVnd()).isEqualTo(170_000L);
        assertThat(holQuote.segments()).extracting(PriceRuleService.SegmentPrice::appliedKind)
                .containsExactly(PriceRuleKind.WEEKDAY, PriceRuleKind.HOLIDAY);

        // Delete holiday rule and verify fallback to WEEKDAY
        mvc.perform(delete("/api/v1/owner/price-rules/{id}", holidayRuleId).with(asOwner(ownerId)))
                .andExpect(status().isNoContent());

        PriceRuleService.PriceQuote afterDelete = priceRuleService.calculatePrice(courtId, holStart, holStart.plusSeconds(3600));
        assertThat(afterDelete.subtotalVnd()).isEqualTo(140_000L);
    }

    @Test
    void blocksRejectOccupyingBookingsAndBlacklistSupportsSoftRemoval() throws Exception {
        UUID ownerId = insertUser("Chủ Sân Block", "owner.block@datsan.vn", "TKBLOCK1", "MEMBER", "OWNER");
        UUID memberId = insertUser("Thành viên X", "member.x@datsan.vn", "TKMEM001", "MEMBER");
        UUID venueId = insertVenue(ownerId, "Cụm Block", "25 Giảng Võ");
        UUID sportId = insertSport("Bóng đá " + UUID.randomUUID());
        UUID courtId = insertCourt(venueId, sportId, "Sân 5A");

        Instant bookingStart = Instant.now().plusSeconds(86_400);
        Instant bookingEnd = bookingStart.plusSeconds(3600);
        jdbc.update("""
                insert into bookings (id, booking_code, court_id, booking_type, member_account_id,
                    created_by_account_id, status, starts_at, ends_at, created_at)
                values (?, 'DSBLOCK1', ?, 'MEMBER_BOOKING', ?, ?, 'CONFIRMED', ?, ?, now())
                """, UUID.randomUUID(), courtId, memberId, memberId,
                java.sql.Timestamp.from(bookingStart), java.sql.Timestamp.from(bookingEnd));

        // Overlapping block -> 409 BLOCK_CONFLICTS_BOOKING
        mvc.perform(post("/api/v1/owner/courts/{id}/blocks", courtId)
                        .with(asOwner(ownerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"startAt":"%s","endAt":"%s","reason":"Sửa đèn"}
                                """.formatted(bookingStart.plusSeconds(1800), bookingEnd.plusSeconds(1800))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("BLOCK_CONFLICTS_BOOKING"));

        // Non-overlapping block succeeds and can be deleted
        Instant freeStart = bookingEnd.plusSeconds(3600);
        MvcResult blockResult = mvc.perform(post("/api/v1/owner/courts/{id}/blocks", courtId)
                        .with(asOwner(ownerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"startAt":"%s","endAt":"%s","reason":"Bảo trì"}
                                """.formatted(freeStart, freeStart.plusSeconds(3600))))
                .andExpect(status().isCreated())
                .andReturn();
        String blockId = JsonPath.read(blockResult.getResponse().getContentAsString(), "$.id");

        mvc.perform(get("/api/v1/owner/courts/{id}/blocks", courtId).with(asOwner(ownerId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)));

        mvc.perform(delete("/api/v1/owner/blocks/{id}", blockId).with(asOwner(ownerId)))
                .andExpect(status().isNoContent());

        // Blacklist lifecycle
        MvcResult blResult = mvc.perform(post("/api/v1/owner/blacklist-entries")
                        .with(asOwner(ownerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "memberAccountCode": "tkmem001",
                                  "relatedBookingCode": "DSBLOCK1",
                                  "debtAmount": 120000,
                                  "reason": "Không thanh toán tiền nước"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.member.accountCode").value("TKMEM001"))
                .andExpect(jsonPath("$.debtAmount").value(120000))
                .andReturn();
        String entryId = JsonPath.read(blResult.getResponse().getContentAsString(), "$.id");

        assertThat(blacklistService.isMemberBlacklisted(venueId, memberId)).isTrue();

        // Duplicate active blacklist entry -> 409
        mvc.perform(post("/api/v1/owner/blacklist-entries")
                        .with(asOwner(ownerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"memberAccountCode":"TKMEM001","debtAmount":0,"reason":"Trùng"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("BLACKLIST_ENTRY_EXISTS"));

        // Soft remove
        mvc.perform(delete("/api/v1/owner/blacklist-entries/{id}", entryId).with(asOwner(ownerId)))
                .andExpect(status().isNoContent());

        assertThat(blacklistService.isMemberBlacklisted(venueId, memberId)).isFalse();

        mvc.perform(get("/api/v1/owner/blacklist-entries", entryId).with(asOwner(ownerId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)));

        mvc.perform(get("/api/v1/owner/blacklist-entries?includeRemoved=true").with(asOwner(ownerId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].removedAt").isNotEmpty());
    }

    private UUID insertUser(String fullName, String email, String accountCode, String... roles) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into users (id, account_code, full_name, email, normalized_email, status, created_at, updated_at)
                values (?, ?, ?, ?, ?, 'ACTIVE', now(), now())
                """, id, accountCode, fullName, email, email.toLowerCase());
        for (String role : roles) {
            jdbc.update("insert into user_roles (user_id, role) values (?, ?)", id, role);
        }
        return id;
    }

    private UUID insertVenue(UUID ownerId, String name, String address) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into venues (id, owner_account_id, name, address, status, created_at)
                values (?, ?, ?, ?, 'ACTIVE', now())
                """, id, ownerId, name, address);
        return id;
    }

    private UUID insertSport(String name) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into sports (id, name) values (?, ?)", id, name);
        return id;
    }

    private UUID insertCourt(UUID venueId, UUID sportId, String name) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into courts (id, venue_id, sport_id, court_name, status, created_at)
                values (?, ?, ?, ?, 'ACTIVE', now())
                """, id, venueId, sportId, name);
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
