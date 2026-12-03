package vn.datsan.backend.auth.security;

import java.io.IOException;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import vn.datsan.backend.common.exception.ErrorResponseWriter;

/** Lỗi xác thực ở security filter, trả cùng schema JSON với lỗi MVC. */
@Component
@RequiredArgsConstructor
public class ApiAuthenticationEntryPoint implements AuthenticationEntryPoint {
    private final ErrorResponseWriter errors;

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception
    ) throws IOException {
        if (exception instanceof AccountLockedException) {
            errors.write(
                request,
                response,
                HttpStatus.FORBIDDEN,
                "ACCOUNT_LOCKED",
                "Tài khoản đã bị khóa."
            );
            return;
        }

        if (exception instanceof OAuth2AuthenticationException) {
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer error=\"invalid_token\"");

            if (isExpired(exception)) {
                errors.write(
                    request,
                    response,
                    HttpStatus.UNAUTHORIZED,
                    "TOKEN_EXPIRED",
                    "Phiên đăng nhập đã hết hạn."
                );
            } else {
                errors.write(
                    request,
                    response,
                    HttpStatus.UNAUTHORIZED,
                    "INVALID_TOKEN",
                    "Phiên đăng nhập không hợp lệ."
                );
            }
            return;
        }

        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        errors.write(
            request,
            response,
            HttpStatus.UNAUTHORIZED,
            "AUTHENTICATION_REQUIRED",
            "Vui lòng đăng nhập."
        );
    }

    private static boolean isExpired(AuthenticationException exception) {
        return exception.getCause() instanceof JwtValidationException validation
            && validation.getErrors().stream().anyMatch(error ->
                error.getDescription() != null
                    && error.getDescription().contains("expired"));
    }
}
