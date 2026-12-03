package vn.datsan.backend.auth.oauth2;

import java.io.IOException;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import vn.datsan.backend.auth.config.AuthProperties;
import vn.datsan.backend.auth.oauth2.GoogleLoginService.GoogleProfile;
import vn.datsan.backend.auth.service.SessionService;
import vn.datsan.backend.auth.service.SessionService.IssuedSession;
import vn.datsan.backend.auth.web.CsrfCookies;
import vn.datsan.backend.auth.web.RefreshCookies;

/**
 * Sau khi Spring Security đã xác minh ID token của Google: ánh xạ sang User DatSan,
 * đặt cookie refresh rồi redirect về frontend. Không đưa token lên URL; frontend
 * gọi POST /auth/refresh để lấy access token.
 */
@Component
@RequiredArgsConstructor
public class GoogleLoginSuccessHandler implements AuthenticationSuccessHandler {
    private static final Logger audit = LoggerFactory.getLogger("AUDIT.auth");

    private final GoogleLoginService googleLogin;
    private final SessionService sessions;
    private final RefreshCookies refreshCookies;
    private final AuthProperties properties;

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) throws IOException {
        // Session HTTP chỉ phục vụ handshake OAuth2; API không dùng nó để đăng nhập.
        HttpSession httpSession = request.getSession(false);

        if (httpSession != null) {
            httpSession.invalidate();
        }

        if (!(authentication.getPrincipal() instanceof OidcUser oidcUser)) {
            redirectFailure(response, "OAUTH2_LOGIN_FAILED");
            return;
        }

        UUID userId;

        try {
            userId = googleLogin.resolveUser(new GoogleProfile(
                oidcUser.getIssuer().toString(),
                oidcUser.getSubject(),
                oidcUser.getEmail(),
                Boolean.TRUE.equals(oidcUser.getEmailVerified()),
                oidcUser.getFullName(),
                oidcUser.getPicture()
            ));
        } catch (OAuth2LoginRejectedException ex) {
            redirectFailure(response, ex.getCode());
            return;
        }

        IssuedSession session = sessions.create(userId);

        audit.info("login_success userId={} method=google", userId);

        response.addHeader(
            HttpHeaders.SET_COOKIE,
            refreshCookies.create(session.refreshToken(), session.sessionExpiresAt()).toString()
        );
        CsrfCookies.ensureIssued(request);
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.sendRedirect(properties.publicBaseUrl() + properties.oauth2().successPath());
    }

    private void redirectFailure(HttpServletResponse response, String code) throws IOException {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.sendRedirect(
            properties.publicBaseUrl() + properties.oauth2().failurePath() + "?error=" + code
        );
    }
}
