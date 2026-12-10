package vn.datsan.backend.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.datsan.backend.payment.PaymentFixture.as;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.ObjectMapper;
import vn.datsan.backend.payment.PaymentFixture;
import vn.datsan.backend.user.UserTestData;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ReportApiTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired jakarta.persistence.EntityManager entityManager;
    @Autowired ObjectMapper json;

    @Test
    void memberReportsBookingAndAdminResolvesIt() throws Exception {
        PaymentFixture fixture = new PaymentFixture(jdbc);
        PaymentFixture.Place place = fixture.place("Chủ sân");
        UUID member = fixture.user("Thành viên", "MEMBER");
        String bookingCode = PaymentFixture.code();
        UUID booking = fixture.memberBooking(place, member, bookingCode, "CONFIRMED", Instant.now());
        UUID admin = UserTestData.insertUser(jdbc, "MEMBER", "ADMIN");
        String evidence = upload(member);

        String created = mvc.perform(post("/api/v1/reports").with(as(member))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"title":"Sân không mở cửa","content":"Đến đúng giờ nhưng sân khóa.",
                     "relatedBookingId":"%s","attachmentUploadIds":["%s"]}
                    """.formatted(booking, evidence)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("OPEN"))
            .andExpect(jsonPath("$.relatedBookingCode").value(bookingCode))
            .andExpect(jsonPath("$.attachments[0].fileName").value("bang-chung.png"))
            .andExpect(jsonPath("$.resolution").doesNotExist())
            .andReturn().getResponse().getContentAsString();
        String reportId = json.readTree(created).get("id").asString();

        entityManager.flush();
        assertThat(jdbc.queryForObject("select venue_id from reports where id = ?", UUID.class,
            UUID.fromString(reportId))).isEqualTo(place.venueId());

        // Chủ sân của địa điểm cũng được báo cáo về đơn này.
        mvc.perform(post("/api/v1/reports").with(as(place.ownerId(), "MEMBER", "OWNER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Khách gây ồn\",\"content\":\"...\",\"relatedBookingId\":\"%s\"}"
                    .formatted(booking)))
            .andExpect(status().isCreated());

        mvc.perform(get("/api/v1/reports/me").with(as(member)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items.length()").value(1))
            .andExpect(jsonPath("$.items[0].reporter").doesNotExist());

        mvc.perform(get("/api/v1/admin/reports").param("status", "OPEN").with(as(member)))
            .andExpect(status().isForbidden());

        mvc.perform(get("/api/v1/admin/reports").param("status", "OPEN").param("size", "100")
                .with(as(admin, "MEMBER", "ADMIN")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[?(@.id == '%s')].reporter.fullName".formatted(reportId))
                .value("Thành viên"));

        mvc.perform(post("/api/v1/admin/reports/{id}/resolutions", reportId)
                .with(as(admin, "MEMBER", "ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"note\":\"Đã nhắc chủ sân, hoàn tiền cho khách.\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("RESOLVED"))
            .andExpect(jsonPath("$.resolution.note").value("Đã nhắc chủ sân, hoàn tiền cho khách."));

        mvc.perform(post("/api/v1/admin/reports/{id}/resolutions", reportId)
                .with(as(admin, "MEMBER", "ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"note\":\"Lần hai\"}"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("REPORT_ALREADY_RESOLVED"));

        entityManager.flush();
        assertThat(jdbc.queryForObject(
            "select count(*) from notifications where recipient_account_id = ? and title = 'Báo cáo đã được xử lý'",
            Integer.class, member)).isEqualTo(1);
    }

    @Test
    void cannotReferenceOthersBookingOrEvidenceAndValidatesInput() throws Exception {
        PaymentFixture fixture = new PaymentFixture(jdbc);
        PaymentFixture.Place place = fixture.place("Chủ sân khác");
        UUID owner = fixture.user("Chủ đơn", "MEMBER");
        UUID stranger = fixture.user("Người lạ", "MEMBER");
        UUID booking = fixture.memberBooking(place, owner, PaymentFixture.code(), "CONFIRMED", Instant.now());
        String othersEvidence = upload(owner);

        mvc.perform(post("/api/v1/reports").with(as(stranger))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"T\",\"content\":\"C\",\"relatedBookingId\":\"%s\"}".formatted(booking)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors[0].field").value("relatedBookingId"));

        mvc.perform(post("/api/v1/reports").with(as(stranger))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"T\",\"content\":\"C\",\"attachmentUploadIds\":[\"%s\"]}"
                    .formatted(othersEvidence)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors[0].field").value("attachmentUploadIds[0]"));

        mvc.perform(post("/api/v1/reports").with(as(stranger))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\" \",\"content\":\"%s\"}".formatted("x".repeat(5001))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors[*].field").value(
                org.hamcrest.Matchers.containsInAnyOrder("title", "content")));
    }

    private String upload(UUID userId) throws Exception {
        String body = mvc.perform(multipart("/api/v1/uploads")
                .file(new MockMultipartFile("file", "bang-chung.png", "image/png", UserTestData.PNG))
                .param("purpose", "REPORT_EVIDENCE")
                .with(as(userId)))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("id").asString();
    }
}
