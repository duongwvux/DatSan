package vn.datsan.backend.auth.web;

import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Các endpoint xác thực bằng cookie refresh. Trình duyệt tự gửi cookie nên chỉ
 * nhóm này cần CSRF token và kiểm tra Origin; API Bearer thì không.
 */
public final class CookieAuthEndpoints {
    private static final Set<String> PATHS = Set.of(
        "/api/v1/auth/refresh",
        "/api/v1/auth/logout"
    );

    private CookieAuthEndpoints() {
    }

    public static boolean matches(HttpServletRequest request) {
        return "POST".equals(request.getMethod())
            && PATHS.contains(request.getRequestURI());
    }
}
