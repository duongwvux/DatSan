package vn.datsan.backend.auth.config;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Cấu hình xác thực, tiền tố {@code datsan.auth}.
 *
 * @param publicBaseUrl origin công khai của ứng dụng (frontend và backend cùng origin);
 *                      dùng cho link trong email và redirect sau Google
 * @param allowedOrigins origin được phép gọi các endpoint xác thực bằng cookie
 */
@ConfigurationProperties("datsan.auth")
public record AuthProperties(
    @DefaultValue("http://localhost:5173") String publicBaseUrl,
    @DefaultValue("http://localhost:5173") List<String> allowedOrigins,
    @DefaultValue("15m") Duration accessTokenTtl,
    @DefaultValue("7d") Duration sessionTtl,
    @DefaultValue("24h") Duration emailVerificationTtl,
    @DefaultValue("15m") Duration passwordResetTtl,
    @DefaultValue("60s") Duration resendCooldown,
    @DefaultValue Login login,
    @DefaultValue Jwt jwt,
    @DefaultValue Cookie cookie,
    @DefaultValue OAuth2 oauth2
) {

    public record Login(
        @DefaultValue("5") int maxFailures,
        @DefaultValue("15m") Duration lockDuration
    ) {
    }

    /**
     * @param privateKeyLocation vị trí khóa riêng RSA dạng PEM PKCS#8, ví dụ
     *                           {@code file:/run/secrets/jwt.pem}. Để trống thì sinh
     *                           khóa tạm trong bộ nhớ, chỉ phù hợp khi phát triển.
     */
    public record Jwt(
        @DefaultValue("datsan") String issuer,
        @DefaultValue("datsan-api") String audience,
        @DefaultValue("datsan-1") String keyId,
        @DefaultValue("") String privateKeyLocation
    ) {
    }

    /** @param secure phải là true ở môi trường HTTPS; chỉ tắt khi chạy HTTP ở máy dev. */
    public record Cookie(
        @DefaultValue("true") boolean secure
    ) {
    }

    /** Đường dẫn frontend (cùng origin) để redirect sau khi đăng nhập Google. */
    public record OAuth2(
        @DefaultValue("/auth/callback") String successPath,
        @DefaultValue("/login") String failurePath
    ) {
    }
}
