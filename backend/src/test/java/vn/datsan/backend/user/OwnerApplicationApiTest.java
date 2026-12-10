package vn.datsan.backend.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.datsan.backend.payment.PaymentFixture.as;

import java.util.List;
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

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class OwnerApplicationApiTest {
    private static final List<String> TYPES =
        List.of("BUSINESS_REGISTRATION", "LAND_USE_OR_LEASE", "FIRE_SAFETY", "FACILITY_EQUIPMENT");

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired jakarta.persistence.EntityManager entityManager;
    @Autowired ObjectMapper json;

    @Test
    void memberSubmitsApplicationAndAdminApprovalMakesThemOwner() throws Exception {
        UUID member = UserTestData.insertUser(jdbc, "MEMBER");
        UUID admin = UserTestData.insertUser(jdbc, "MEMBER", "ADMIN");
        UUID sport = sport();

        mvc.perform(get("/api/v1/owner-applications/me").with(as(member)))
            .andExpect(status().isNotFound());

        String body = mvc.perform(post("/api/v1/owner-applications").with(as(member))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody(sport, documents(member, TYPES))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andExpect(jsonPath("$.proposedVenueName").value("Sân cầu lông Hòa Bình"))
            // Không trả lại CCCD, số tài khoản.
            .andExpect(jsonPath("$.nationalId").doesNotExist())
            .andExpect(jsonPath("$.bankAccountNumber").doesNotExist())
            .andReturn().getResponse().getContentAsString();
        String applicationId = json.readTree(body).get("id").asString();

        entityManager.flush();
        assertThat(jdbc.queryForObject(
            "select phone from owner_applications where id = ?", String.class, UUID.fromString(applicationId)))
            .isEqualTo("+84987654321");
        assertThat(jdbc.queryForObject(
            "select count(*) from owner_application_documents where application_id = ?",
            Integer.class, UUID.fromString(applicationId))).isEqualTo(4);
        assertThat(jdbc.queryForObject(
            "select count(*) from notifications where recipient_account_id = ?", Integer.class, admin))
            .isEqualTo(1);

        // Q15: còn hồ sơ chờ duyệt thì không nộp thêm.
        mvc.perform(post("/api/v1/owner-applications").with(as(member))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody(sport, documents(member, TYPES))))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("OWNER_APPLICATION_PENDING"));

        // Quản trị viên xem được giấy tờ qua đường dẫn có khóa, rồi duyệt (API của TV4).
        String detail = mvc.perform(get("/api/v1/admin/owner-applications/{id}", applicationId)
                .with(as(admin, "MEMBER", "ADMIN")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.documents.length()").value(4))
            .andReturn().getResponse().getContentAsString();
        String documentUrl = json.readTree(detail).get("documents").get(0).get("url").asString();
        mvc.perform(get(documentUrl)).andExpect(status().isOk());

        mvc.perform(post("/api/v1/admin/owner-applications/{id}/decisions", applicationId)
                .with(as(admin, "MEMBER", "ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"decision\":\"APPROVED\"}"))
            .andExpect(status().isOk());

        mvc.perform(get("/api/v1/owner-applications/me").with(as(member)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("APPROVED"))
            .andExpect(jsonPath("$.decidedAt").isNotEmpty());

        mvc.perform(post("/api/v1/owner-applications").with(as(member, "MEMBER", "OWNER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody(sport, documents(member, TYPES))))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("ALREADY_OWNER"));
    }

    @Test
    void rejectsMissingDocumentsForeignUploadsAndInvalidFields() throws Exception {
        UUID member = UserTestData.insertUser(jdbc, "MEMBER");
        UUID other = UserTestData.insertUser(jdbc, "MEMBER");
        UUID sport = sport();

        mvc.perform(post("/api/v1/owner-applications").with(as(member))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody(sport, documents(member, TYPES.subList(0, 3)))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors[0].field").value("documents"));

        mvc.perform(post("/api/v1/owner-applications").with(as(member))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody(sport, documents(other, TYPES))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors[0].field").value("documents[0].uploadId"));

        mvc.perform(post("/api/v1/owner-applications").with(as(member))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody(UUID.randomUUID(), documents(member, TYPES))
                    .replace("\"0987654321\"", "\"123\"")
                    .replace("\"001099012345\"", "\"12345\"")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors[*].field").value(org.hamcrest.Matchers.hasItem("nationalId")));

        mvc.perform(post("/api/v1/owner-applications").with(as(member))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody(UUID.randomUUID(), documents(member, TYPES)).replace("\"0987654321\"", "\"123\"")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors[*].field").value(
                org.hamcrest.Matchers.containsInAnyOrder("phone", "sportIds")));

        assertThat(jdbc.queryForObject(
            "select count(*) from owner_applications where applicant_account_id = ?", Integer.class, member))
            .isZero();
    }

    private UUID sport() {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into sports (id, name) values (?, ?)", id, "Cầu lông " + id);
        return id;
    }

    private String documents(UUID uploader, List<String> types) throws Exception {
        StringBuilder items = new StringBuilder();
        for (String type : types) {
            String body = mvc.perform(multipart("/api/v1/uploads")
                    .file(new MockMultipartFile("file", type + ".pdf", "application/pdf", UploadApiTest.PDF))
                    .param("purpose", "OWNER_DOCUMENT")
                    .with(as(uploader)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
            if (!items.isEmpty()) {
                items.append(',');
            }
            items.append("{\"type\":\"%s\",\"uploadId\":\"%s\"}"
                .formatted(type, json.readTree(body).get("id").asString()));
        }
        return "[" + items + "]";
    }

    private static String requestBody(UUID sportId, String documents) {
        return """
            {"dateOfBirth":"1990-05-20","nationalId":"001099012345","nationalIdIssueDate":"2021-06-01",
             "permanentAddress":"Ba Đình, Hà Nội","phone":"0987654321",
             "businessName":"HKD Hòa Bình","registeredAddress":"Ba Đình, Hà Nội","businessSector":"Thể thao",
             "businessCapital":500000000,"employeeCount":5,"establishmentSubject":"Cá nhân",
             "proposedVenueName":"Sân cầu lông Hòa Bình","proposedVenueAddress":"12 Kim Mã, Hà Nội",
             "sportIds":["%s"],"proposedAreaM2":800,"proposedCourtCount":4,"openingHours":"06:00-22:00",
             "facilityDescription":"Thảm chuẩn thi đấu",
             "bankName":"MB Bank","bankAccountNumber":"0912345678","bankAccountHolder":"NGUYEN VAN A",
             "documents":%s}
            """.formatted(sportId, documents);
    }
}
