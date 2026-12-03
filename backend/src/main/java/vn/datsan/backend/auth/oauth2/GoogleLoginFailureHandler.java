package vn.datsan.backend.auth.oauth2;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import vn.datsan.backend.auth.config.AuthProperties;

/**
 * Google lỗi hoặc người dùng hủy: không tạo phiên, redirect về trang đăng nhập với
 * mã an toàn. Không đưa lỗi thô của Google ra URL.
 */
@Component
@RequiredArgsConstructor
public class GoogleLoginFailureHandler implements AuthenticationFailureHandler {
    private static final Logger log = LoggerFactory.getLogger(GoogleLoginFailureHandler.class);

    private final AuthProperties properties;

    @Override
    public void onAuthenticationFailure(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception
    ) throws IOException {
        HttpSession httpSession = request.getSession(false);

        if (httpSession != null) {
            httpSession.invalidate();
        }

        String errorCode = exception instanceof OAuth2AuthenticationException oauth2
            ? oauth2.getError().getErrorCode()
            : null;

        boolean cancelled = OAuth2ErrorCodes.ACCESS_DENIED.equals(errorCode);

        log.warn("Google login failed: error={}", errorCode);

        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.sendRedirect(
            properties.publicBaseUrl()
                + properties.oauth2().failurePath()
                + "?error="
                + (cancelled ? "OAUTH2_CANCELLED" : "OAUTH2_LOGIN_FAILED")
        );
    }
}
