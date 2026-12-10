package vn.datsan.backend.user;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.datsan.backend.payment.PaymentFixture.as;

import java.util.Arrays;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class UploadApiTest {
    static final byte[] PNG = UserTestData.PNG;
    static final byte[] PDF = UserTestData.PDF;

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;

    @Test
    void publicImageIsServedToAnyoneWithDetectedType() throws Exception {
        UUID member = UserTestData.insertUser(jdbc, "MEMBER");

        JsonNode uploaded = upload(member, "AVATAR", "../../anh dai dien.png", "image/jpeg", PNG);

        String url = uploaded.get("url").asString();
        org.assertj.core.api.Assertions.assertThat(url).isEqualTo("/api/v1/uploads/" + uploaded.get("id").asString());
        org.assertj.core.api.Assertions.assertThat(uploaded.get("fileName").asString()).isEqualTo("anh dai dien.png");
        // Loại tệp lấy từ nội dung, không theo Content-Type người dùng gửi.
        org.assertj.core.api.Assertions.assertThat(uploaded.get("contentType").asString()).isEqualTo("image/png");

        mvc.perform(get(url))
            .andExpect(status().isOk())
            .andExpect(header().string("Content-Type", "image/png"))
            .andExpect(header().string("X-Content-Type-Options", "nosniff"))
            .andExpect(header().string("Cache-Control", containsString("public")))
            .andExpect(content().bytes(PNG));
    }

    @Test
    void privateDocumentIsHiddenExceptForUploaderAdminOrKeyedLink() throws Exception {
        UUID member = UserTestData.insertUser(jdbc, "MEMBER");
        UUID other = UserTestData.insertUser(jdbc, "MEMBER");
        UUID admin = UserTestData.insertUser(jdbc, "MEMBER", "ADMIN");

        JsonNode uploaded = upload(member, "OWNER_DOCUMENT", "giay-phep.pdf", "application/pdf", PDF);
        UUID id = UUID.fromString(uploaded.get("id").asString());

        org.assertj.core.api.Assertions.assertThat(uploaded.get("url").isNull()).isTrue();
        String keyedUrl = jdbc.queryForObject("select storage_key from files where id = ?", String.class, id);
        org.assertj.core.api.Assertions.assertThat(keyedUrl).startsWith("/api/v1/uploads/" + id + "?key=");

        mvc.perform(get("/api/v1/uploads/{id}", id)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/uploads/{id}", id).param("key", "sai-khoa")).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/uploads/{id}", id).with(as(other))).andExpect(status().isNotFound());

        mvc.perform(get("/api/v1/uploads/{id}", id).with(as(member)))
            .andExpect(status().isOk())
            .andExpect(header().string("Content-Type", "application/pdf"))
            .andExpect(header().string("Cache-Control", containsString("no-store")));
        mvc.perform(get("/api/v1/uploads/{id}", id).with(as(admin, "MEMBER", "ADMIN")))
            .andExpect(status().isOk());
        mvc.perform(get(keyedUrl)).andExpect(status().isOk()).andExpect(content().bytes(PDF));
    }

    @Test
    void rejectsWrongTypeFakeContentEmptyAndOversizedFiles() throws Exception {
        UUID member = UserTestData.insertUser(jdbc, "MEMBER");

        // PDF không dùng làm ảnh đại diện.
        mvc.perform(multipart("/api/v1/uploads")
                .file(new MockMultipartFile("file", "a.pdf", "application/pdf", PDF))
                .param("purpose", "AVATAR").with(as(member)))
            .andExpect(status().isUnsupportedMediaType())
            .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));

        // Đuôi .png nhưng nội dung là HTML.
        mvc.perform(multipart("/api/v1/uploads")
                .file(new MockMultipartFile("file", "x.png", "image/png", "<script>alert(1)</script>".getBytes()))
                .param("purpose", "VENUE_IMAGE").with(as(member)))
            .andExpect(status().isUnsupportedMediaType());

        mvc.perform(multipart("/api/v1/uploads")
                .file(new MockMultipartFile("file", "rong.png", "image/png", new byte[0]))
                .param("purpose", "AVATAR").with(as(member)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors[0].field").value("file"));

        mvc.perform(multipart("/api/v1/uploads").param("purpose", "AVATAR").with(as(member)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        mvc.perform(multipart("/api/v1/uploads")
                .file(new MockMultipartFile("file", "a.png", "image/png", PNG))
                .param("purpose", "KHONG_CO").with(as(member)))
            .andExpect(status().isBadRequest());

        byte[] big = Arrays.copyOf(PNG, 5 * 1024 * 1024 + 1);
        mvc.perform(multipart("/api/v1/uploads")
                .file(new MockMultipartFile("file", "lon.png", "image/png", big))
                .param("purpose", "AVATAR").with(as(member)))
            .andExpect(status().isContentTooLarge())
            .andExpect(jsonPath("$.code").value("FILE_TOO_LARGE"));
    }

    @Test
    void uploadRequiresLoginAndUnknownFileIsNotFound() throws Exception {
        mvc.perform(multipart("/api/v1/uploads")
                .file(new MockMultipartFile("file", "a.png", "image/png", PNG))
                .param("purpose", "AVATAR"))
            .andExpect(status().isUnauthorized());

        mvc.perform(get("/api/v1/uploads/{id}", UUID.randomUUID()))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void openApiDocsArePublic() throws Exception {
        mvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.paths['/api/v1/uploads']").exists())
            .andExpect(jsonPath("$.paths['/api/v1/owner-applications']").exists());
        mvc.perform(get("/swagger-ui/index.html"))
            .andExpect(status().isOk())
            .andExpect(header().string("Content-Type", startsWith("text/html")));
    }

    private JsonNode upload(UUID userId, String purpose, String name, String type, byte[] bytes) throws Exception {
        String body = mvc.perform(multipart("/api/v1/uploads")
                .file(new MockMultipartFile("file", name, type, bytes))
                .param("purpose", purpose)
                .with(as(userId)))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        return json.readTree(body);
    }
}
