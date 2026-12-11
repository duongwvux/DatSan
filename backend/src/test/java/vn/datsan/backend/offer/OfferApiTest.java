package vn.datsan.backend.offer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.datsan.backend.payment.PaymentFixture.as;

import java.time.LocalDate;
import java.time.ZoneId;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import tools.jackson.databind.ObjectMapper;
import vn.datsan.backend.payment.PaymentFixture;
import vn.datsan.backend.user.UserTestData;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class OfferApiTest {
    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager entityManager;
    @Autowired ObjectMapper json;

    @Test
    void ownerRegistersDiscountCodeAndAdminApprovesIt() throws Exception {
        PaymentFixture fixture = new PaymentFixture(jdbc);
        PaymentFixture.Place place = fixture.place("Chủ sân mã");
        UUID admin = UserTestData.insertUser(jdbc, "MEMBER", "ADMIN");
        String code = uniqueCode();
        LocalDate from = LocalDate.now(VN);
        LocalDate to = from.plusDays(30);

        String created = mvc.perform(asOwner(post("/api/v1/owner/discount-codes"), place)
                .content("""
                    {"code":" %s ","courtIds":["%s"],"validFrom":"%s","validTo":"%s","percentOff":15}
                    """.formatted(code.toLowerCase(), place.courtId(), from, to)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.code").value(code))
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andExpect(jsonPath("$.percentOff").value(15))
            .andExpect(jsonPath("$.validFrom").value(from.toString()))
            .andExpect(jsonPath("$.validTo").value(to.toString()))
            .andExpect(jsonPath("$.courtNames[0]").value("Sân 1"))
            .andExpect(jsonPath("$.venueName").value("Sân cầu lông Thành Công"))
            .andExpect(jsonPath("$.rejectionReason").isEmpty())
            .andReturn().getResponse().getContentAsString();
        String id = json.readTree(created).get("id").asString();

        // Mã hết hiệu lực vào đầu ngày sau validTo theo giờ Việt Nam.
        entityManager.flush();
        assertThat(jdbc.queryForObject("select valid_until from discount_codes where id = ?",
                java.time.OffsetDateTime.class, UUID.fromString(id)).toInstant())
            .isEqualTo(to.plusDays(1).atStartOfDay(VN).toInstant());

        mvc.perform(get("/api/v1/owner/discount-codes").with(as(place.ownerId(), "MEMBER", "OWNER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].id").value(id));

        mvc.perform(get("/api/v1/admin/discount-codes").param("size", "100").with(asAdmin(admin)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[*].id").value(hasItem(id)));

        mvc.perform(decide("/api/v1/admin/discount-codes/{id}/decisions", id, admin, "{\"decision\":\"APPROVED\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("APPROVED"));

        mvc.perform(decide("/api/v1/admin/discount-codes/{id}/decisions", id, admin,
                "{\"decision\":\"REJECTED\",\"reason\":\"Lần hai\"}"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("CONTENT_ALREADY_DECIDED"));

        mvc.perform(get("/api/v1/admin/discount-codes").param("status", "APPROVED").param("size", "100")
                .with(asAdmin(admin)))
            .andExpect(jsonPath("$.items[*].id").value(hasItem(id)));

        entityManager.flush();
        assertThat(jdbc.queryForObject("select approval_status from discount_codes where id = ?",
            String.class, UUID.fromString(id))).isEqualTo("APPROVED");
        assertThat(fixture.count("""
            select count(*) from notifications where recipient_account_id = ? and notification_type = 'CONTENT_DECIDED'
            """, place.ownerId())).isEqualTo(1);
        assertThat(fixture.count("select count(*) from notifications where recipient_account_id = ?", admin))
            .isEqualTo(1);
    }

    @Test
    void discountCodeValidation() throws Exception {
        PaymentFixture fixture = new PaymentFixture(jdbc);
        PaymentFixture.Place place = fixture.place("Chủ sân A");
        PaymentFixture.Place other = fixture.place("Chủ sân B");
        String code = uniqueCode();
        LocalDate today = LocalDate.now(VN);

        mvc.perform(asOwner(post("/api/v1/owner/discount-codes"), place)
                .content(codeBody(code, place.courtId(), today, today, 10)))
            .andExpect(status().isCreated());

        // Trùng mã (kể cả của địa điểm khác), sân không thuộc địa điểm, khoảng ngày ngược.
        mvc.perform(asOwner(post("/api/v1/owner/discount-codes"), other)
                .content(codeBody(code, place.courtId(), today.plusDays(2), today.plusDays(1), 10)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder("code", "courtIds", "validTo")));

        mvc.perform(asOwner(post("/api/v1/owner/discount-codes"), place)
                .content(codeBody(uniqueCode(), place.courtId(), today.minusDays(5), today.minusDays(1), 10)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors[0].code").value("IN_PAST"));

        mvc.perform(asOwner(post("/api/v1/owner/discount-codes"), place)
                .content(codeBody("a!", place.courtId(), today, today, 0)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder("code", "percentOff")));

        UUID member = fixture.user("Thành viên", "MEMBER");
        mvc.perform(get("/api/v1/owner/discount-codes").with(as(member)))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/discount-codes").with(as(place.ownerId(), "MEMBER", "OWNER")))
            .andExpect(status().isForbidden());
    }

    @Test
    void announcementIsPublicOnlyAfterApprovalAndUntilItExpires() throws Exception {
        PaymentFixture fixture = new PaymentFixture(jdbc);
        PaymentFixture.Place place = fixture.place("Chủ sân thông báo");
        UUID admin = UserTestData.insertUser(jdbc, "MEMBER", "ADMIN");
        String image = upload(place.ownerId(), "ANNOUNCEMENT_IMAGE");

        String created = mvc.perform(asOwner(post("/api/v1/owner/announcements"), place)
                .content("""
                    {"title":" Giảm 20%% giờ trưa ","content":"Áp dụng 11h–13h.","imageUploadIds":["%s"]}
                    """.formatted(image)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.title").value("Giảm 20% giờ trưa"))
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andExpect(jsonPath("$.imageUrls[0]").value("/api/v1/uploads/" + image))
            .andExpect(jsonPath("$.approvedAt").isEmpty())
            .andExpect(jsonPath("$.visibleUntil").isEmpty())
            .andReturn().getResponse().getContentAsString();
        String id = json.readTree(created).get("id").asString();

        mvc.perform(get("/api/v1/announcements").param("venueId", place.venueId().toString()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items.length()").value(0));

        mvc.perform(decide("/api/v1/admin/announcements/{id}/decisions", id, admin,
                "{\"decision\":\"REJECTED\",\"reason\":\"  \"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors[0].field").value("reason"));

        mvc.perform(decide("/api/v1/admin/announcements/{id}/decisions", id, admin, "{\"decision\":\"APPROVED\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("APPROVED"))
            .andExpect(jsonPath("$.approvedAt").isNotEmpty())
            .andExpect(jsonPath("$.visibleUntil").isNotEmpty());

        // Không cần đăng nhập.
        mvc.perform(get("/api/v1/announcements").param("venueId", place.venueId().toString()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].id").value(id))
            .andExpect(jsonPath("$.items[0].venueName").value("Sân cầu lông Thành Công"))
            .andExpect(jsonPath("$.items[0].imageUrls[0]").value("/api/v1/uploads/" + image));
        mvc.perform(get("/api/v1/announcements").param("size", "100"))
            .andExpect(jsonPath("$.items[*].id").value(hasItem(id)));

        // Quá 3 tháng thì thôi hiển thị (BR-VEN-03); địa điểm bị ẩn cũng không hiển thị.
        entityManager.flush();
        jdbc.update("update announcements set visible_until = ? where id = ?",
            PaymentFixture.utc(java.time.Instant.now().minusSeconds(60)), UUID.fromString(id));
        mvc.perform(get("/api/v1/announcements").param("size", "100"))
            .andExpect(jsonPath("$.items[*].id").value(not(hasItem(id))));

        entityManager.clear();
        jdbc.update("update announcements set visible_until = ? where id = ?",
            PaymentFixture.utc(java.time.Instant.now().plusSeconds(3600)), UUID.fromString(id));
        jdbc.update("update venues set status = 'HIDDEN' where id = ?", place.venueId());
        mvc.perform(get("/api/v1/announcements").param("venueId", place.venueId().toString()))
            .andExpect(jsonPath("$.items.length()").value(0));
    }

    @Test
    void announcementRejectsForeignImagesAndCanBeRejectedWithReason() throws Exception {
        PaymentFixture fixture = new PaymentFixture(jdbc);
        PaymentFixture.Place place = fixture.place("Chủ sân C");
        UUID admin = UserTestData.insertUser(jdbc, "MEMBER", "ADMIN");
        UUID stranger = fixture.user("Người lạ", "MEMBER");
        String foreign = upload(stranger, "ANNOUNCEMENT_IMAGE");
        String avatar = upload(place.ownerId(), "AVATAR");

        mvc.perform(asOwner(post("/api/v1/owner/announcements"), place)
                .content("{\"title\":\"T\",\"content\":\"C\",\"imageUploadIds\":[\"%s\"]}".formatted(foreign)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors[0].field").value("imageUploadIds[0]"));
        mvc.perform(asOwner(post("/api/v1/owner/announcements"), place)
                .content("{\"title\":\"T\",\"content\":\"C\",\"imageUploadIds\":[\"%s\"]}".formatted(avatar)))
            .andExpect(status().isBadRequest());
        mvc.perform(asOwner(post("/api/v1/owner/announcements"), place)
                .content("{\"title\":\" \",\"content\":\"\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder("title", "content")));

        String created = mvc.perform(asOwner(post("/api/v1/owner/announcements"), place)
                .content("{\"title\":\"Bảo trì sân\",\"content\":\"Nghỉ thứ Hai.\"}"))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        String id = json.readTree(created).get("id").asString();

        mvc.perform(decide("/api/v1/admin/announcements/{id}/decisions", id, admin,
                "{\"decision\":\"REJECTED\",\"reason\":\" Thiếu thời gian cụ thể \"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("REJECTED"))
            .andExpect(jsonPath("$.rejectionReason").value("Thiếu thời gian cụ thể"));

        mvc.perform(get("/api/v1/owner/announcements").with(as(place.ownerId(), "MEMBER", "OWNER")))
            .andExpect(jsonPath("$.items[0].rejectionReason").value("Thiếu thời gian cụ thể"));
        mvc.perform(get("/api/v1/admin/announcements").param("status", "REJECTED").param("size", "100")
                .with(asAdmin(admin)))
            .andExpect(jsonPath("$.items[*].id").value(hasItem(id)));
        mvc.perform(decide("/api/v1/admin/announcements/{id}/decisions", UUID.randomUUID().toString(), admin,
                "{\"decision\":\"APPROVED\"}"))
            .andExpect(status().isNotFound());
    }

    private static MockHttpServletRequestBuilder asOwner(MockHttpServletRequestBuilder request,
                                                        PaymentFixture.Place place) {
        return request.with(as(place.ownerId(), "MEMBER", "OWNER")).contentType(MediaType.APPLICATION_JSON);
    }

    private static MockHttpServletRequestBuilder decide(String path, String id, UUID admin, String body) {
        return post(path, id).with(asAdmin(admin)).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor asAdmin(UUID admin) {
        return as(admin, "MEMBER", "ADMIN");
    }

    private static String codeBody(String code, UUID court, LocalDate from, LocalDate to, int percent) {
        return "{\"code\":\"%s\",\"courtIds\":[\"%s\"],\"validFrom\":\"%s\",\"validTo\":\"%s\",\"percentOff\":%d}"
            .formatted(code, court, from, to, percent);
    }

    private static String uniqueCode() {
        return "TV1" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
    }

    private String upload(UUID userId, String purpose) throws Exception {
        String body = mvc.perform(multipart("/api/v1/uploads")
                .file(new MockMultipartFile("file", "anh.png", "image/png", UserTestData.PNG))
                .param("purpose", purpose)
                .with(as(userId)))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("id").asString();
    }
}
