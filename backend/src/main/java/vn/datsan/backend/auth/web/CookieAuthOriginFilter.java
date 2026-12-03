package vn.datsan.backend.auth.web;

import java.io.IOException;
import java.net.URI;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import vn.datsan.backend.common.exception.ErrorResponseWriter;

/**
 * Kiểm tra Origin (hoặc Referer khi không có Origin) theo allowlist chính xác cho các
 * POST xác thực bằng cookie. Thiếu cả hai thì từ chối.
 */
public class CookieAuthOriginFilter extends OncePerRequestFilter {
    private final List<String> allowedOrigins;
    private final ErrorResponseWriter errors;

    public CookieAuthOriginFilter(List<String> allowedOrigins, ErrorResponseWriter errors) {
        this.allowedOrigins = allowedOrigins.stream()
            .map(CookieAuthOriginFilter::stripTrailingSlash)
            .toList();
        this.errors = errors;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !CookieAuthEndpoints.matches(request);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain
    ) throws ServletException, IOException {
        String origin = request.getHeader(HttpHeaders.ORIGIN);

        if (origin == null) {
            origin = originOf(request.getHeader(HttpHeaders.REFERER));
        }

        if (origin == null || !allowedOrigins.contains(stripTrailingSlash(origin))) {
            errors.write(
                request,
                response,
                HttpStatus.FORBIDDEN,
                "CSRF_INVALID",
                "Yêu cầu không được phép từ nguồn này."
            );
            return;
        }

        chain.doFilter(request, response);
    }

    private static String originOf(String referer) {
        if (referer == null) {
            return null;
        }

        try {
            URI uri = URI.create(referer);

            if (uri.getScheme() == null || uri.getHost() == null) {
                return null;
            }

            String origin = uri.getScheme() + "://" + uri.getHost();

            return uri.getPort() == -1 ? origin : origin + ":" + uri.getPort();
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static String stripTrailingSlash(String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
