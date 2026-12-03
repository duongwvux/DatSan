package vn.datsan.backend.auth.web;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.auth.config.AuthProperties;

/**
 * Cookie refresh: host-only, HttpOnly, SameSite=Lax, chỉ gửi tới các endpoint auth.
 * Khi xóa phải dùng đúng name/path đã đặt.
 */
@Component
@RequiredArgsConstructor
public class RefreshCookies {
    public static final String NAME = "datsan_refresh";
    public static final String PATH = "/api/v1/auth";

    private final AuthProperties properties;
    private final Clock clock;

    /** Hạn cookie bằng thời gian còn lại của phiên. */
    public ResponseCookie create(String rawToken, Instant sessionExpiresAt) {
        Duration remaining = Duration.between(clock.instant(), sessionExpiresAt);

        return base(rawToken)
            .maxAge(remaining.isNegative() ? Duration.ZERO : remaining)
            .build();
    }

    public ResponseCookie clear() {
        return base("").maxAge(Duration.ZERO).build();
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(NAME, value)
            .httpOnly(true)
            .secure(properties.cookie().secure())
            .sameSite("Lax")
            .path(PATH);
    }
}
