package vn.datsan.backend.common.ratelimit;

import java.io.IOException;
import java.time.Duration;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import vn.datsan.backend.common.exception.ErrorResponseWriter;

/**
 * Giới hạn tần suất request theo IP bằng token bucket (Bucket4j), trả 429 {@code RATE_LIMITED}
 * kèm {@code Retry-After}. Chạy trước Spring Security để request bị chặn không tốn công xác thực.
 *
 * <p>IP lấy từ {@code request.getRemoteAddr()}: sau reverse proxy, {@code ForwardedHeaderFilter}
 * ({@code server.forward-headers-strategy: framework}) đã thay bằng IP của client.
 * Bucket giữ trong bộ nhớ của một instance, đủ cho triển khai một backend.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
@EnableConfigurationProperties(RateLimitProperties.class)
public class RateLimitFilter extends OncePerRequestFilter {
    private static final String API = "/api/";
    /** VNPAY gọi IPN từ máy chủ của cổng; không chặn để không mất kết quả thanh toán. */
    private static final String VNPAY_CALLBACKS = "/api/v1/payments/vnpay/";
    private static final Set<String> SENSITIVE_AUTH = Set.of(
        "/api/v1/auth/login",
        "/api/v1/auth/register",
        "/api/v1/auth/password-reset-requests",
        "/api/v1/auth/password-resets",
        "/api/v1/auth/email-verification-requests",
        "/api/v1/auth/email-verifications"
    );
    private static final String UPLOADS = "/api/v1/uploads";

    private final RateLimitProperties properties;
    private final ErrorResponseWriter errorWriter;
    private final Cache<String, Bucket> buckets = Caffeine.newBuilder()
        .expireAfterAccess(Duration.ofMinutes(10))
        .maximumSize(100_000)
        .build();

    public RateLimitFilter(RateLimitProperties properties, ErrorResponseWriter errorWriter) {
        this.properties = properties;
        this.errorWriter = errorWriter;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return !properties.enabled() || !uri.startsWith(API) || uri.startsWith(VNPAY_CALLBACKS);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain
    ) throws ServletException, IOException {
        Group group = groupOf(request);
        Bucket bucket = buckets.get(group.name() + ':' + request.getRemoteAddr(), key -> newBucket(group));
        ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);

        if (probe.isConsumed()) {
            chain.doFilter(request, response);
            return;
        }

        long retryAfter = Math.max(1, TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill()) + 1);
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfter));
        errorWriter.write(
            request,
            response,
            HttpStatus.TOO_MANY_REQUESTS,
            "RATE_LIMITED",
            "Bạn thao tác quá nhanh, vui lòng thử lại sau %d giây.".formatted(retryAfter)
        );
    }

    private static Group groupOf(HttpServletRequest request) {
        boolean post = "POST".equals(request.getMethod());
        String uri = request.getRequestURI();

        if (post && SENSITIVE_AUTH.contains(uri)) {
            return Group.AUTH;
        }
        if (post && UPLOADS.equals(uri)) {
            return Group.UPLOAD;
        }
        return Group.API;
    }

    private Bucket newBucket(Group group) {
        int perMinute = switch (group) {
            case AUTH -> properties.authPerMinute();
            case UPLOAD -> properties.uploadPerMinute();
            case API -> properties.apiPerMinute();
        };

        return Bucket.builder()
            .addLimit(Bandwidth.builder()
                .capacity(perMinute)
                .refillGreedy(perMinute, Duration.ofMinutes(1))
                .build())
            .build();
    }

    private enum Group {
        AUTH,
        UPLOAD,
        API
    }
}
