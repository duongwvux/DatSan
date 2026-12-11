package vn.datsan.backend.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.datsan.backend.payment.PaymentFixture.as;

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

import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class UserProfileApiTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;

    @Test
    void updatesProfileFieldsAndKeepsOmittedOnes() throws Exception {
        UUID user = UserTestData.insertUser(jdbc, "MEMBER");
        String phone = UserTestData.randomPhone();
        String localPhone = "0" + phone.substring(3);

        mvc.perform(json(patch("/api/v1/users/me").with(as(user)), """
                {"fullName":"  Trần Thị B  ","gender":"FEMALE","dateOfBirth":"1999-02-03",
                 "contactAddress":"  Đống Đa, Hà Nội ","phone":"%s",
                 "email":"hacker@example.com","roles":["ADMIN"]}
                """.formatted(localPhone)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.fullName").value("Trần Thị B"))
            .andExpect(jsonPath("$.gender").value("FEMALE"))
            .andExpect(jsonPath("$.dateOfBirth").value("1999-02-03"))
            .andExpect(jsonPath("$.contactAddress").value("Đống Đa, Hà Nội"))
            .andExpect(jsonPath("$.phone").value(phone))
            .andExpect(jsonPath("$.accountCode").isNotEmpty())
            .andExpect(jsonPath("$.roles.length()").value(1));

        // Chỉ gửi họ tên: các trường khác giữ nguyên; địa chỉ rỗng thì xóa.
        mvc.perform(json(patch("/api/v1/users/me").with(as(user)), """
                {"fullName":"Trần Thị C","contactAddress":""}
                """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.fullName").value("Trần Thị C"))
            .andExpect(jsonPath("$.gender").value("FEMALE"))
            .andExpect(jsonPath("$.phone").value(phone))
            .andExpect(jsonPath("$.contactAddress").doesNotExist());

        assertThat(jdbc.queryForObject("select email from users where id = ?", String.class, user))
            .doesNotContain("hacker");
    }

    @Test
    void rejectsInvalidValuesAndPhoneOfAnotherAccount() throws Exception {
        String takenPhone = UserTestData.randomPhone();
        UserTestData.insertUserWithPhone(jdbc, takenPhone, "MEMBER");
        UUID user = UserTestData.insertUser(jdbc, "MEMBER");

        mvc.perform(json(patch("/api/v1/users/me").with(as(user)), """
                {"fullName":" A ","phone":"12345","dateOfBirth":"2030-01-01"}
                """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors[*].field").value(
                org.hamcrest.Matchers.containsInAnyOrder("fullName", "phone", "dateOfBirth")));

        mvc.perform(json(patch("/api/v1/users/me").with(as(user)), """
                {"phone":"%s"}
                """.formatted(takenPhone)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("PHONE_ALREADY_EXISTS"));

        mvc.perform(json(patch("/api/v1/users/me"), "{\"fullName\":\"Ai đó\"}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void avatarMustBeOwnAvatarUpload() throws Exception {
        UUID user = UserTestData.insertUser(jdbc, "MEMBER");
        UUID other = UserTestData.insertUser(jdbc, "MEMBER");

        String mine = uploadId(user, "AVATAR");
        String othersAvatar = uploadId(other, "AVATAR");
        String document = uploadId(user, "OWNER_DOCUMENT");

        mvc.perform(json(patch("/api/v1/users/me").with(as(user)), "{\"avatarUploadId\":\"%s\"}".formatted(mine)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.avatarUrl").value("/api/v1/uploads/" + mine));

        for (String id : new String[] {othersAvatar, document, UUID.randomUUID().toString()}) {
            mvc.perform(json(patch("/api/v1/users/me").with(as(user)), "{\"avatarUploadId\":\"%s\"}".formatted(id)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("avatarUploadId"));
        }
    }

    private String uploadId(UUID userId, String purpose) throws Exception {
        String body = mvc.perform(multipart("/api/v1/uploads")
                .file(new MockMultipartFile("file", "a.png", "image/png", UploadApiTest.PNG))
                .param("purpose", purpose)
                .with(as(userId)))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("id").asString();
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder builder, String body) {
        return builder.contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
