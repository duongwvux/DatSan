package vn.datsan.backend.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import jakarta.servlet.http.Cookie;
import vn.datsan.backend.auth.oauth2.GoogleLoginSuccessHandler;
import vn.datsan.backend.auth.web.RefreshCookies;
import vn.datsan.backend.user.entity.Gender;
import vn.datsan.backend.user.service.UserAccountService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"test", "google"})
@TestPropertySource(properties = {
    "GOOGLE_CLIENT_ID=test-client-id",
    "GOOGLE_CLIENT_SECRET=test-client-secret"
})
@Import(AuthTestConfig.class)
class GoogleOAuth2FlowTest {

    @Autowired MockMvc mvc;
    @Autowired GoogleLoginSuccessHandler successHandler;
    @Autowired UserAccountService accounts;

    @Test
    void authorizationRequestUsesPkceStateNonceAndPublicRedirectUri() throws Exception {
        MvcResult result = mvc.perform(get("/oauth2/authorization/google"))
            .andExpect(status().is3xxRedirection())
            .andReturn();

        String location = result.getResponse().getHeader(HttpHeaders.LOCATION);

        assertThat(location).startsWith("https://accounts.google.com/o/oauth2/v2/auth");
        assertThat(location).contains("client_id=test-client-id");
        assertThat(location).contains("state=");
        assertThat(location).contains("nonce=");
        assertThat(location).contains("code_challenge=");
        assertThat(location).contains("code_challenge_method=S256");
        assertThat(location).contains("scope=openid%20email%20profile");
        assertThat(location).contains(
            "redirect_uri=http://localhost:5173/login/oauth2/code/google"
        );
        assertThat(location).doesNotContain("test-client-secret");
    }

    @Test
    void callbackWithUnknownStateRedirectsToLoginWithoutSession() throws Exception {
        MvcResult result = mvc.perform(get("/login/oauth2/code/google")
                .param("code", "fake-code")
                .param("state", "fake-state"))
            .andExpect(status().is3xxRedirection())
            .andReturn();

        assertThat(result.getResponse().getHeader(HttpHeaders.LOCATION))
            .isEqualTo("http://localhost:5173/login?error=OAUTH2_LOGIN_FAILED");
        assertThat(result.getResponse().getCookie(RefreshCookies.NAME)).isNull();
    }

    @Test
    void successHandlerSetsRefreshCookieAndRedirectsWithoutTokenInUrl() throws Exception {
        MockHttpServletResponse response = handleSuccess(newEmail(), true);

        assertThat(response.getRedirectedUrl()).isEqualTo("http://localhost:5173/auth/callback");

        Cookie refresh = response.getCookie(RefreshCookies.NAME);

        assertThat(refresh).isNotNull();
        assertThat(refresh.isHttpOnly()).isTrue();
        assertThat(response.getRedirectedUrl()).doesNotContain(refresh.getValue());
    }

    @Test
    void successHandlerRejectsEmailCollisionWithSafeCode() throws Exception {
        String email = newEmail();
        accounts.createLocalMember("Nguyen Van A", email, vn.datsan.backend.user.UserTestData.randomPhone(), Gender.MALE, LocalDate.of(2000, 1, 1), "Cầu Giấy, Hà Nội");

        MockHttpServletResponse response = handleSuccess(email, true);

        assertThat(response.getRedirectedUrl())
            .isEqualTo("http://localhost:5173/login?error=OAUTH2_ACCOUNT_LINK_REQUIRED");
        assertThat(response.getCookie(RefreshCookies.NAME)).isNull();
    }

    private MockHttpServletResponse handleSuccess(String email, boolean verified) throws Exception {
        Instant now = Instant.now();

        OidcIdToken idToken = new OidcIdToken(
            "id-token-value",
            now,
            now.plusSeconds(300),
            Map.of(
                "iss", "https://accounts.google.com",
                "sub", "sub-" + UUID.randomUUID(),
                "email", email,
                "email_verified", verified,
                "name", "Nguyen Van A"
            )
        );

        DefaultOidcUser principal = new DefaultOidcUser(
            List.of(new SimpleGrantedAuthority("OIDC_USER")),
            idToken
        );

        MockHttpServletResponse response = new MockHttpServletResponse();

        successHandler.onAuthenticationSuccess(
            new MockHttpServletRequest(),
            response,
            new TestingAuthenticationToken(principal, null)
        );

        return response;
    }

    private static String newEmail() {
        return "google-" + UUID.randomUUID() + "@example.com";
    }
}
