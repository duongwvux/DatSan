package vn.datsan.backend.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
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
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import vn.datsan.backend.auth.repository.AuthSessionRepository;
import vn.datsan.backend.user.entity.Role;
import vn.datsan.backend.user.entity.User;
import vn.datsan.backend.user.entity.UserStatus;
import vn.datsan.backend.user.repository.UserRepository;
import vn.datsan.backend.venue.repository.VenueRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminManagementIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired VenueRepository venues;
    @Autowired AuthSessionRepository sessions;

    @Test
    void adminApprovesAndRejectsOwnerApplicationsAndGrantsRoleAndVenue() throws Exception {
        UUID adminId = insertUser("Admin", "admin@datsan.vn", "TKADMIN1", "MEMBER", "ADMIN");
        UUID applicant1 = insertUser("Ứng viên 1", "app1@datsan.vn", "TKAPP001", "MEMBER");
        UUID applicant2 = insertUser("Ứng viên 2", "app2@datsan.vn", "TKAPP002", "MEMBER");
        UUID sportId = UUID.randomUUID();
        jdbc.update("insert into sports (id, name) values (?, ?)", sportId, "Admin Sport " + sportId);

        UUID app1 = insertApplication(applicant1, sportId, "Sân Ứng Viên 1");
        UUID app2 = insertApplication(applicant2, sportId, "Sân Ứng Viên 2");

        // Non-admin is forbidden
        mvc.perform(get("/api/v1/admin/owner-applications").with(asRole(applicant1, "MEMBER")))
                .andExpect(status().isForbidden());

        // List pending
        mvc.perform(get("/api/v1/admin/owner-applications?status=PENDING").with(asRole(adminId, "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(2)));

        // Reject without reason -> 400 VALIDATION_FAILED
        mvc.perform(post("/api/v1/admin/owner-applications/{id}/decisions", app2)
                        .with(asRole(adminId, "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"decision":"REJECTED","reason":"  "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("reason"));

        // Reject with reason -> REJECTED
        mvc.perform(post("/api/v1/admin/owner-applications/{id}/decisions", app2)
                        .with(asRole(adminId, "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"decision":"REJECTED","reason":"Thiếu giấy PCCC"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.rejectionReason").value("Thiếu giấy PCCC"));

        // Approve app1 -> grants OWNER role (keeps PLAYER) + creates Venue & PayoutAccount + sends Notification
        mvc.perform(post("/api/v1/admin/owner-applications/{id}/decisions", app1)
                        .with(asRole(adminId, "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"decision":"APPROVED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.detail.sportNames", hasSize(1)));

        User updatedApplicant = users.findById(applicant1).orElseThrow();
        assertThat(updatedApplicant.getRoles()).containsExactlyInAnyOrder(Role.MEMBER, Role.OWNER);
        assertThat(venues.findByOwnerAccountId(applicant1)).isPresent();

        Integer notifCount = jdbc.queryForObject(
                "select count(*) from notifications where recipient_account_id = ? and notification_type = 'OWNER_APPLICATION_DECIDED'",
                Integer.class, applicant1);
        assertThat(notifCount).isEqualTo(1);

        // Deciding again -> 409
        mvc.perform(post("/api/v1/admin/owner-applications/{id}/decisions", app1)
                        .with(asRole(adminId, "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"decision":"APPROVED"}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void adminSearchesLocksAndUnlocksUsersAndRevokesSessions() throws Exception {
        UUID adminId = insertUser("Admin User", "admin2@datsan.vn", "TKADMIN2", "MEMBER", "ADMIN");
        UUID targetId = insertUser("Nguyễn Văn B", "vanb@datsan.vn", "TKVANB01", "MEMBER");

        UUID sessionId = UUID.randomUUID();
        Instant now = Instant.now();
        jdbc.update("""
                insert into auth_sessions (id, user_id, created_at, expires_at)
                values (?, ?, ?, ?)
                """, sessionId, targetId, java.sql.Timestamp.from(now), java.sql.Timestamp.from(now.plusSeconds(3600)));

        mvc.perform(get("/api/v1/admin/users").param("q", "TKVANB01").with(asRole(adminId, "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].roles", hasItem("MEMBER")))
                .andExpect(jsonPath("$.items[0].status").value("ACTIVE"));

        // Self-lock rejected
        mvc.perform(post("/api/v1/admin/users/{id}/locks", adminId)
                        .with(asRole(adminId, "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"Test"}
                                """))
                .andExpect(status().isConflict());

        // Lock target user -> LOCKED + revokes all auth sessions
        mvc.perform(post("/api/v1/admin/users/{id}/locks", targetId)
                        .with(asRole(adminId, "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"Spam đặt sân"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LOCKED"))
                .andExpect(jsonPath("$.lockReason").value("Spam đặt sân"))
                .andExpect(jsonPath("$.lockedAt").isNotEmpty());

        assertThat(sessions.findById(sessionId).orElseThrow().getRevokedAt()).isNotNull();
        assertThat(users.findById(targetId).orElseThrow().getStatus()).isEqualTo(UserStatus.LOCKED);

        // Unlock user -> ACTIVE and clears lockReason
        mvc.perform(delete("/api/v1/admin/users/{id}/locks", targetId).with(asRole(adminId, "ADMIN")))
                .andExpect(status().isNoContent());

        User unlocked = users.findById(targetId).orElseThrow();
        assertThat(unlocked.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(unlocked.getLockReason()).isNull();
        assertThat(unlocked.getLockedAt()).isNull();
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

    private UUID insertApplication(UUID applicantId, UUID sportId, String venueName) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into owner_applications (
                    id, applicant_account_id, date_of_birth, national_id, national_id_issue_date,
                    permanent_address, phone, business_name, registered_address, business_sector,
                    business_capital, employee_count, establishment_subject, proposed_venue_name,
                    proposed_venue_address, proposed_area_m2, proposed_court_count, opening_hours,
                    facility_description, bank_bin, bank_name, bank_account_number, bank_account_holder,
                    status, submitted_at
                ) values (
                    ?, ?, '1990-01-01', '001090012345', '2021-05-01',
                    'Hà Nội', '+84901234567', 'HKD Test', 'Hà Nội', 'Thể thao',
                    500000000, 5, 'Cá nhân', ?,
                    '12 Nguyễn Chí Thanh', 800, 4, '06:00-22:00',
                    'Thảm chuẩn', '970422', 'MB Bank', '0912345678', 'NGUYEN VAN A',
                    'PENDING', now()
                )
                """, id, applicantId, venueName);
        jdbc.update("insert into owner_application_sports (application_id, sport_id) values (?, ?)", id, sportId);
        return id;
    }

    private static RequestPostProcessor asRole(UUID userId, String... roles) {
        return jwt().jwt(t -> t.subject(userId.toString()))
                .authorities(java.util.Arrays.stream(roles)
                        .<GrantedAuthority>map(r -> new SimpleGrantedAuthority("ROLE_" + r))
                        .toList());
    }
}
