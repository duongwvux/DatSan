package vn.datsan.backend.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import com.jayway.jsonpath.JsonPath;

import jakarta.servlet.http.Cookie;
import vn.datsan.backend.auth.AuthTestConfig.CapturingMailer;
import vn.datsan.backend.auth.AuthTestConfig.MutableClock;
import vn.datsan.backend.auth.web.RefreshCookies;
import vn.datsan.backend.user.UserTestData;
import vn.datsan.backend.user.repository.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AuthTestConfig.class)
class AuthFlowIntegrationTest {
    private static final String ORIGIN = "http://localhost:5173";
    private static final String PASSWORD = "mat-khau-1234";

    @Autowired MockMvc mvc;
    @Autowired MutableClock clock;
    @Autowired CapturingMailer mailer;
    @Autowired UserRepository users;
    @Autowired TransactionTemplate transactions;

    @BeforeEach
    void resetClock() {
        clock.reset();
    }

    // ---------- Đăng ký và xác thực email ----------

    @Test
    void registerCreatesUnverifiedMemberAndIgnoresRolesInBody() throws Exception {
        String email = newEmail();
        String phone = UserTestData.randomPhone();
        String localPhone = "0" + phone.substring(3);

        mvc.perform(json(post("/api/v1/auth/register"), """
                {"fullName":"Nguyen Van A","gender":"FEMALE","dateOfBirth":"2001-03-15",
                 "contactAddress":"  Cầu Giấy, Hà Nội  ","email":"%s","phone":"%s",
                 "password":"%s","roles":["ADMIN"],"status":"LOCKED"}
                """.formatted(email, localPhone, PASSWORD)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("PENDING_EMAIL_VERIFICATION"))
            .andExpect(jsonPath("$.accessToken").doesNotExist())
            .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));

        Session session = login(email, PASSWORD);

        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, session.bearer()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value(email))
            .andExpect(jsonPath("$.emailVerified").value(false))
            .andExpect(jsonPath("$.roles.length()").value(1))
            .andExpect(jsonPath("$.roles[0]").value("MEMBER"))
            .andExpect(jsonPath("$.phone").value(phone))
            .andExpect(jsonPath("$.gender").value("FEMALE"))
            .andExpect(jsonPath("$.dateOfBirth").value("2001-03-15"))
            .andExpect(jsonPath("$.contactAddress").value("Cầu Giấy, Hà Nội"));

        assertThat(users.findByNormalizedEmail(email).orElseThrow().getPhone())
            .isEqualTo(phone);
    }

    @Test
    void registerRejectsPhoneAlreadyUsedByAnotherAccount() throws Exception {
        String localPhone = "0" + UserTestData.randomPhone().substring(3);
        String first = registerBody(newEmail(), PASSWORD).replaceAll("\"phone\":\"\\d+\"", "\"phone\":\"" + localPhone + "\"");
        String second = registerBody(newEmail(), PASSWORD).replaceAll("\"phone\":\"\\d+\"", "\"phone\":\"" + localPhone + "\"");

        mvc.perform(json(post("/api/v1/auth/register"), first)).andExpect(status().isCreated());
        mvc.perform(json(post("/api/v1/auth/register"), second))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("PHONE_ALREADY_EXISTS"));
    }

    @Test
    void registerRequiresQ03ProfileFields() throws Exception {
        mvc.perform(json(post("/api/v1/auth/register"), """
                {"fullName":"Nguyen Van A","contactAddress":"   ","email":"%s",
                 "phone":"0912345678","password":"%s"}
                """.formatted(newEmail(), PASSWORD)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors[*].field").value(
                org.hamcrest.Matchers.containsInAnyOrder("gender", "dateOfBirth", "contactAddress")))
            .andExpect(jsonPath("$.errors[*].code").value(
                org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.is("REQUIRED"))));

        mvc.perform(json(post("/api/v1/auth/register"),
                registerBody(newEmail(), PASSWORD).replace("\"MALE\"", "\"UNKNOWN\"")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_JSON"));
    }

    @Test
    void registerRejectsTooYoungOrImplausibleDateOfBirth() throws Exception {
        // Mốc 10 tuổi tính theo ngày ở Việt Nam, cùng đồng hồ mà backend dùng.
        java.time.LocalDate today = java.time.LocalDate.ofInstant(
            clock.instant(), java.time.ZoneId.of("Asia/Ho_Chi_Minh"));

        for (String dateOfBirth : new String[] {
                today.minusYears(10).plusDays(1).toString(),
                today.plusDays(1).toString(),
                "1899-12-31"
        }) {
            mvc.perform(json(post("/api/v1/auth/register"),
                    registerBody(newEmail(), PASSWORD).replace("2000-01-01", dateOfBirth)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("dateOfBirth"))
                .andExpect(jsonPath("$.errors[0].code").value("INVALID_DATE"));
        }

        // Tròn 10 tuổi hôm nay thì được đăng ký.
        mvc.perform(json(post("/api/v1/auth/register"),
                registerBody(newEmail(), PASSWORD).replace("2000-01-01", today.minusYears(10).toString())))
            .andExpect(status().isCreated());
    }

    @Test
    void registerRejectsDuplicateEmailRegardlessOfCase() throws Exception {
        String email = newEmail();
        register(email);

        mvc.perform(json(post("/api/v1/auth/register"), registerBody(email.toUpperCase(), PASSWORD)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_EXISTS"))
            .andExpect(jsonPath("$.timestamp").value(org.hamcrest.Matchers.matchesPattern("[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9:.]+Z")))
            .andExpect(jsonPath("$.traceId").exists())
            .andExpect(jsonPath("$.errors").isArray());
    }

    @Test
    void registerValidatesPasswordPhoneAndJson() throws Exception {
        mvc.perform(json(post("/api/v1/auth/register"), registerBody(newEmail(), "ngan")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors[0].field").value("password"));

        // 25 ký tự tiếng Việt 3 byte = 75 byte, vượt giới hạn 72 byte của BCrypt.
        mvc.perform(json(post("/api/v1/auth/register"), registerBody(newEmail(), "ệ".repeat(25))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors[0].field").value("password"));

        mvc.perform(json(post("/api/v1/auth/register"),
                registerBody(newEmail(), PASSWORD).replaceAll("\"phone\":\"\\d+\"", "\"phone\":\"12345\"")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors[0].field").value("phone"));

        mvc.perform(json(post("/api/v1/auth/register"), "{not json"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_JSON"));
    }

    @Test
    void verifyEmailTokenWorksOnceAndResendInvalidatesOldToken() throws Exception {
        String email = newEmail();
        register(email);
        String firstToken = mailer.verificationToken(email);

        // Trong thời gian cooldown thì không phát token mới.
        resend(email);
        assertThat(mailer.verificationToken(email)).isEqualTo(firstToken);

        clock.advance(Duration.ofSeconds(61));
        resend(email);
        String secondToken = mailer.verificationToken(email);
        assertThat(secondToken).isNotEqualTo(firstToken);

        verify(firstToken).andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("EMAIL_VERIFICATION_TOKEN_INVALID"));
        verify(secondToken).andExpect(status().isNoContent());
        verify(secondToken).andExpect(status().isBadRequest());

        Session session = login(email, PASSWORD);

        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, session.bearer()))
            .andExpect(jsonPath("$.emailVerified").value(true));
    }

    @Test
    void verifyEmailTokenExpiresAfter24Hours() throws Exception {
        String email = newEmail();
        register(email);

        clock.advance(Duration.ofHours(24));

        verify(mailer.verificationToken(email)).andExpect(status().isBadRequest());
    }

    @Test
    void resendForUnknownEmailIsNeutral() throws Exception {
        mvc.perform(json(post("/api/v1/auth/email-verification-requests"),
                "{\"email\":\"%s\"}".formatted(newEmail())))
            .andExpect(status().isAccepted());
    }

    // ---------- Đăng nhập và khóa tạm ----------

    @Test
    void loginLocksAfterFiveFailuresAndReopensAfter15Minutes() throws Exception {
        String email = newEmail();
        register(email);

        for (int i = 0; i < 4; i++) {
            attemptLogin(email, "sai-mat-khau")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        }

        attemptLogin(email, "sai-mat-khau")
            .andExpect(status().isTooManyRequests())
            .andExpect(jsonPath("$.code").value("LOGIN_TEMPORARILY_LOCKED"))
            .andExpect(header().exists(HttpHeaders.RETRY_AFTER));

        // Đang khóa thì mật khẩu đúng cũng bị từ chối.
        attemptLogin(email, PASSWORD).andExpect(status().isTooManyRequests());

        clock.advance(Duration.ofMinutes(15));

        attemptLogin(email, PASSWORD).andExpect(status().isOk());
    }

    @Test
    void successfulLoginResetsFailureCounter() throws Exception {
        String email = newEmail();
        register(email);

        for (int i = 0; i < 4; i++) {
            attemptLogin(email, "sai-mat-khau").andExpect(status().isUnauthorized());
        }

        attemptLogin(email, PASSWORD).andExpect(status().isOk());

        for (int i = 0; i < 4; i++) {
            attemptLogin(email, "sai-mat-khau").andExpect(status().isUnauthorized());
        }
    }

    @Test
    void unknownEmailGetsSameErrorAndIsAlsoLocked() throws Exception {
        String email = newEmail();

        for (int i = 0; i < 4; i++) {
            attemptLogin(email, "sai-mat-khau")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        }

        attemptLogin(email, "sai-mat-khau").andExpect(status().isTooManyRequests());
    }

    @Test
    void loginResponseMatchesContract() throws Exception {
        String email = newEmail();
        register(email);

        MvcResult result = attemptLogin(email, PASSWORD)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tokenType").value("Bearer"))
            .andExpect(jsonPath("$.expiresIn").value(900))
            .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
            .andReturn();

        Cookie refresh = result.getResponse().getCookie(RefreshCookies.NAME);

        assertThat(refresh).isNotNull();
        assertThat(refresh.isHttpOnly()).isTrue();
        assertThat(refresh.getPath()).isEqualTo("/api/v1/auth");
        assertThat(refresh.getMaxAge()).isBetween(7 * 86400 - 5, 7 * 86400);
        assertThat(result.getResponse().getHeaders(HttpHeaders.SET_COOKIE))
            .filteredOn(value -> value.startsWith(RefreshCookies.NAME + "="))
            .singleElement()
            .asString()
            .contains("SameSite=Lax");
        // Cấp sẵn CSRF để lần refresh khi tải lại trang không phải gọi /auth/csrf.
        // Kiểm tra header thô: trên Tomcat, header Set-Cookie của ResponseEntity từng ghi đè cookie này.
        assertThat(result.getResponse().getHeaders(HttpHeaders.SET_COOKIE))
            .anyMatch(value -> value.startsWith("XSRF-TOKEN="))
            .anyMatch(value -> value.startsWith(RefreshCookies.NAME + "="));
        // Refresh token không nằm trong body.
        assertThat(result.getResponse().getContentAsString()).doesNotContain(refresh.getValue());
    }

    @Test
    void staleBearerHeaderDoesNotBreakLogin() throws Exception {
        String email = newEmail();
        register(email);

        mvc.perform(json(post("/api/v1/auth/login"), loginBody(email, PASSWORD))
                .header(HttpHeaders.AUTHORIZATION, "Bearer token-cu-khong-hop-le"))
            .andExpect(status().isOk());
    }

    // ---------- Access JWT ----------

    @Test
    void protectedApiRejectsMissingInvalidAndExpiredTokens() throws Exception {
        mvc.perform(get("/api/v1/users/me"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"))
            .andExpect(jsonPath("$.path").value("/api/v1/users/me"));

        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer abc.def.ghi"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));

        String email = newEmail();
        register(email);
        Session session = login(email, PASSWORD);

        // Sửa ký tự đầu của chữ ký. Không sửa ký tự cuối: chữ ký RS256 256 byte nên ký tự
        // base64url cuối có 4 bit đệm, đổi A↔B có thể giải mã ra đúng chữ ký cũ (test chập chờn).
        String token = session.accessToken();
        int signatureStart = token.lastIndexOf('.') + 1;
        char first = token.charAt(signatureStart);
        String tampered = token.substring(0, signatureStart)
            + (first == 'A' ? 'B' : 'A')
            + token.substring(signatureStart + 1);

        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + tampered))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));

        clock.advance(Duration.ofMinutes(15).plusSeconds(1));

        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, session.bearer()))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("TOKEN_EXPIRED"));
    }

    // ---------- Refresh và logout ----------

    @Test
    void refreshRequiresCsrfTokenAndAllowedOrigin() throws Exception {
        String email = newEmail();
        register(email);
        Session session = login(email, PASSWORD);

        mvc.perform(post("/api/v1/auth/refresh")
                .header(HttpHeaders.ORIGIN, ORIGIN)
                .cookie(session.refreshCookie()))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("CSRF_INVALID"));

        mvc.perform(post("/api/v1/auth/refresh")
                .header(HttpHeaders.ORIGIN, "https://evil.example")
                .header("X-XSRF-TOKEN", session.csrfCookie().getValue())
                .cookie(session.refreshCookie(), session.csrfCookie()))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("CSRF_INVALID"));

        mvc.perform(post("/api/v1/auth/refresh")
                .header("X-XSRF-TOKEN", session.csrfCookie().getValue())
                .cookie(session.refreshCookie(), session.csrfCookie()))
            .andExpect(status().isForbidden());

        // Các lần bị từ chối ở trên không tiêu thụ token.
        refresh(session).andExpect(status().isOk());
    }

    @Test
    void bearerRequestsKeepCsrfCookie() throws Exception {
        String email = newEmail();
        register(email);
        Session session = login(email, PASSWORD);

        // Request Bearer từng kích hoạt CsrfAuthenticationStrategy: cookie XSRF-TOKEN bị ghi đè
        // thành rỗng (và sống 8 ngày vì cookie customizer), lần tải trang sau phải gọi /auth/csrf.
        MvcResult me = mvc.perform(get("/api/v1/users/me")
                .header(HttpHeaders.AUTHORIZATION, session.bearer())
                .cookie(session.csrfCookie()))
            .andExpect(status().isOk())
            .andReturn();

        assertThat(me.getResponse().getHeaders(HttpHeaders.SET_COOKIE))
            .noneMatch(value -> value.startsWith("XSRF-TOKEN="));

        refresh(session).andExpect(status().isOk());
    }

    @Test
    void csrfEndpointIssuesUsableToken() throws Exception {
        String email = newEmail();
        register(email);
        Session session = login(email, PASSWORD);

        MvcResult csrf = mvc.perform(get("/api/v1/auth/csrf"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.headerName").value("X-XSRF-TOKEN"))
            .andReturn();

        Cookie csrfCookie = csrf.getResponse().getCookie("XSRF-TOKEN");
        String token = JsonPath.read(csrf.getResponse().getContentAsString(), "$.token");

        mvc.perform(post("/api/v1/auth/refresh")
                .header(HttpHeaders.ORIGIN, ORIGIN)
                .header("X-XSRF-TOKEN", token)
                .cookie(session.refreshCookie(), csrfCookie))
            .andExpect(status().isOk());
    }

    @Test
    void refreshRotatesTokenAndReuseRevokesWholeSession() throws Exception {
        String email = newEmail();
        register(email);
        Session first = login(email, PASSWORD);

        MvcResult rotated = refresh(first)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").exists())
            .andReturn();

        Session second = first.rotatedBy(rotated);

        assertThat(second.refreshCookie().getValue()).isNotEqualTo(first.refreshCookie().getValue());

        // Rotation không kéo dài hạn tuyệt đối của phiên.
        clock.advance(Duration.ofDays(1));
        MvcResult rotatedAgain = refresh(second).andExpect(status().isOk()).andReturn();
        Session third = second.rotatedBy(rotatedAgain);

        assertThat(third.refreshCookie().getMaxAge()).isBetween(6 * 86400 - 5, 6 * 86400);

        // Gửi lại token đã dùng: cả phiên bị thu hồi.
        refresh(first)
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));

        refresh(third).andExpect(status().isUnauthorized());

        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, third.bearer()))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    void reuseInOneSessionDoesNotRevokeOtherSessions() throws Exception {
        String email = newEmail();
        register(email);
        Session phone = login(email, PASSWORD);
        Session laptop = login(email, PASSWORD);

        refresh(phone).andExpect(status().isOk());
        refresh(phone).andExpect(status().isUnauthorized());

        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, laptop.bearer()))
            .andExpect(status().isOk());
        refresh(laptop).andExpect(status().isOk());
    }

    @Test
    void sessionExpiresAfterSevenDaysEvenWithRotation() throws Exception {
        String email = newEmail();
        register(email);
        Session session = login(email, PASSWORD);

        clock.advance(Duration.ofDays(6));
        Session rotated = session.rotatedBy(refresh(session).andExpect(status().isOk()).andReturn());

        clock.advance(Duration.ofDays(1));

        refresh(rotated)
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("TOKEN_EXPIRED"));
    }

    @Test
    void refreshWithoutCookieOrWithUnknownTokenIsRejected() throws Exception {
        String email = newEmail();
        register(email);
        Session session = login(email, PASSWORD);

        mvc.perform(post("/api/v1/auth/refresh")
                .header(HttpHeaders.ORIGIN, ORIGIN)
                .header("X-XSRF-TOKEN", session.csrfCookie().getValue())
                .cookie(session.csrfCookie()))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));

        mvc.perform(post("/api/v1/auth/refresh")
                .header(HttpHeaders.ORIGIN, ORIGIN)
                .header("X-XSRF-TOKEN", session.csrfCookie().getValue())
                .cookie(new Cookie(RefreshCookies.NAME, "khong-ton-tai"), session.csrfCookie()))
            .andExpect(status().isUnauthorized());

        // Token lạ không được phép làm hỏng phiên thật.
        refresh(session).andExpect(status().isOk());
    }

    @Test
    void logoutRevokesSessionAndIsIdempotent() throws Exception {
        String email = newEmail();
        register(email);
        Session session = login(email, PASSWORD);

        MvcResult logout = mvc.perform(post("/api/v1/auth/logout")
                .header(HttpHeaders.ORIGIN, ORIGIN)
                .header("X-XSRF-TOKEN", session.csrfCookie().getValue())
                .cookie(session.refreshCookie(), session.csrfCookie()))
            .andExpect(status().isNoContent())
            .andReturn();

        assertThat(logout.getResponse().getCookie(RefreshCookies.NAME).getMaxAge()).isZero();

        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, session.bearer()))
            .andExpect(status().isUnauthorized());
        refresh(session).andExpect(status().isUnauthorized());

        // Không còn phiên vẫn trả 204.
        mvc.perform(post("/api/v1/auth/logout")
                .header(HttpHeaders.ORIGIN, ORIGIN)
                .header("X-XSRF-TOKEN", session.csrfCookie().getValue())
                .cookie(session.csrfCookie()))
            .andExpect(status().isNoContent());
    }

    // ---------- Mật khẩu ----------

    @Test
    void passwordResetChangesPasswordRevokesSessionsAndClearsLock() throws Exception {
        String email = newEmail();
        register(email);
        Session session = login(email, PASSWORD);

        for (int i = 0; i < 5; i++) {
            attemptLogin(email, "sai-mat-khau");
        }

        mvc.perform(json(post("/api/v1/auth/password-reset-requests"),
                "{\"email\":\"%s\"}".formatted(email)))
            .andExpect(status().isAccepted());

        String token = mailer.resetToken(email);
        String newPassword = "mat-khau-moi-5678";

        mvc.perform(json(post("/api/v1/auth/password-resets"),
                "{\"token\":\"%s\",\"newPassword\":\"ngan\"}".formatted(token)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        resetPassword(token, newPassword).andExpect(status().isNoContent());
        resetPassword(token, "mat-khau-khac-9999")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("PASSWORD_RESET_TOKEN_INVALID"));

        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, session.bearer()))
            .andExpect(status().isUnauthorized());
        refresh(session).andExpect(status().isUnauthorized());

        attemptLogin(email, PASSWORD).andExpect(status().isUnauthorized());
        attemptLogin(email, newPassword).andExpect(status().isOk());
    }

    @Test
    void passwordResetTokenExpiresAfter15MinutesAndUnknownEmailIsNeutral() throws Exception {
        String email = newEmail();
        register(email);

        mvc.perform(json(post("/api/v1/auth/password-reset-requests"),
                "{\"email\":\"%s\"}".formatted(newEmail())))
            .andExpect(status().isAccepted());

        mvc.perform(json(post("/api/v1/auth/password-reset-requests"),
                "{\"email\":\"%s\"}".formatted(email)))
            .andExpect(status().isAccepted());

        clock.advance(Duration.ofMinutes(15));

        resetPassword(mailer.resetToken(email), "mat-khau-moi-5678")
            .andExpect(status().isBadRequest());
    }

    @Test
    void verificationTokenCannotBeUsedAsResetToken() throws Exception {
        String email = newEmail();
        register(email);

        resetPassword(mailer.verificationToken(email), "mat-khau-moi-5678")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("PASSWORD_RESET_TOKEN_INVALID"));

        // Dùng sai mục đích không làm mất token xác thực.
        verify(mailer.verificationToken(email)).andExpect(status().isNoContent());
    }

    @Test
    void changePasswordRequiresCurrentPasswordAndRevokesSessions() throws Exception {
        String email = newEmail();
        register(email);
        Session session = login(email, PASSWORD);
        String newPassword = "mat-khau-moi-5678";

        mvc.perform(json(post("/api/v1/users/me/password-changes"),
                "{\"currentPassword\":\"sai\",\"newPassword\":\"%s\"}".formatted(newPassword)))
            .andExpect(status().isUnauthorized());

        mvc.perform(json(post("/api/v1/users/me/password-changes"),
                "{\"currentPassword\":\"sai\",\"newPassword\":\"%s\"}".formatted(newPassword))
                .header(HttpHeaders.AUTHORIZATION, session.bearer()))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors[0].field").value("currentPassword"));

        mvc.perform(json(post("/api/v1/users/me/password-changes"),
                "{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}".formatted(PASSWORD, newPassword))
                .header(HttpHeaders.AUTHORIZATION, session.bearer()))
            .andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, session.bearer()))
            .andExpect(status().isUnauthorized());
        attemptLogin(email, newPassword).andExpect(status().isOk());
    }

    // ---------- Admin khóa tài khoản ----------

    @Test
    void lockedAccountIsBlockedEverywhere() throws Exception {
        String email = newEmail();
        register(email);
        Session session = login(email, PASSWORD);

        transactions.executeWithoutResult(tx ->
            users.findByNormalizedEmail(email).orElseThrow().lock(clock.instant()));

        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, session.bearer()))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));

        refresh(session)
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));

        // Đăng nhập trả lỗi trung tính, không lộ trạng thái khóa.
        attemptLogin(email, PASSWORD)
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));

        // Mở khóa không hồi sinh phiên cũ.
        transactions.executeWithoutResult(tx ->
            users.findByNormalizedEmail(email).orElseThrow().unlock(clock.instant()));

        refresh(session).andExpect(status().isUnauthorized());
    }

    // ---------- Tiện ích ----------

    private record Session(String accessToken, Cookie refreshCookie, Cookie csrfCookie) {
        String bearer() {
            return "Bearer " + accessToken;
        }

        Session rotatedBy(MvcResult result) throws Exception {
            return new Session(
                JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken"),
                result.getResponse().getCookie(RefreshCookies.NAME),
                csrfCookie
            );
        }
    }

    private static String newEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder builder, String body) {
        return builder.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static String registerBody(String email, String password) {
        return """
            {"fullName":"Nguyen Van A","gender":"MALE","dateOfBirth":"2000-01-01",
             "contactAddress":"Cầu Giấy, Hà Nội","email":"%s","phone":"%s","password":"%s"}
            """.formatted(email, "0" + UserTestData.randomPhone().substring(3), password);
    }

    private static String loginBody(String email, String password) {
        return "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password);
    }

    @Test
    void signInMethodsReportsLocalPasswordAndRequiresLogin() throws Exception {
        String email = newEmail();
        register(email);
        Session session = login(email, PASSWORD);

        mvc.perform(get("/api/v1/users/me/sign-in-methods")
                .header(HttpHeaders.AUTHORIZATION, session.bearer()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.hasPassword").value(true))
            .andExpect(jsonPath("$.providers").isEmpty());

        mvc.perform(get("/api/v1/users/me/sign-in-methods"))
            .andExpect(status().isUnauthorized());
    }

    private void register(String email) throws Exception {
        mvc.perform(json(post("/api/v1/auth/register"), registerBody(email, PASSWORD)))
            .andExpect(status().isCreated());
    }

    private void resend(String email) throws Exception {
        mvc.perform(json(post("/api/v1/auth/email-verification-requests"),
                "{\"email\":\"%s\"}".formatted(email)))
            .andExpect(status().isAccepted());
    }

    private org.springframework.test.web.servlet.ResultActions verify(String token) throws Exception {
        return mvc.perform(json(post("/api/v1/auth/email-verifications"),
            "{\"token\":\"%s\"}".formatted(token)));
    }

    private org.springframework.test.web.servlet.ResultActions resetPassword(
            String token,
            String newPassword
    ) throws Exception {
        return mvc.perform(json(post("/api/v1/auth/password-resets"),
            "{\"token\":\"%s\",\"newPassword\":\"%s\"}".formatted(token, newPassword)));
    }

    private org.springframework.test.web.servlet.ResultActions attemptLogin(
            String email,
            String password
    ) throws Exception {
        return mvc.perform(json(post("/api/v1/auth/login"), loginBody(email, password)));
    }

    private Session login(String email, String password) throws Exception {
        MvcResult result = attemptLogin(email, password).andExpect(status().isOk()).andReturn();

        return new Session(
            JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken"),
            result.getResponse().getCookie(RefreshCookies.NAME),
            result.getResponse().getCookie("XSRF-TOKEN")
        );
    }

    private org.springframework.test.web.servlet.ResultActions refresh(Session session) throws Exception {
        return mvc.perform(post("/api/v1/auth/refresh")
            .header(HttpHeaders.ORIGIN, ORIGIN)
            .header("X-XSRF-TOKEN", session.csrfCookie().getValue())
            .cookie(session.refreshCookie(), session.csrfCookie()));
    }
}
