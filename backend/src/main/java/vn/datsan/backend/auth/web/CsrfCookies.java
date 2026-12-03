package vn.datsan.backend.auth.web;

import org.springframework.security.web.csrf.CsrfToken;

import jakarta.servlet.http.HttpServletRequest;

public final class CsrfCookies {
    private CsrfCookies() {
    }

    /**
     * Token CSRF được nạp trễ; đọc giá trị để Spring Security ghi cookie XSRF-TOKEN
     * vào response. Gọi khi vừa cấp cookie refresh để lần refresh kế tiếp có sẵn token.
     */
    public static void ensureIssued(HttpServletRequest request) {
        if (request.getAttribute(CsrfToken.class.getName()) instanceof CsrfToken token) {
            token.getToken();
        }
    }
}
