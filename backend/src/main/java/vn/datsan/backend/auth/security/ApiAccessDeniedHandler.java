package vn.datsan.backend.auth.security;

import java.io.IOException;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import vn.datsan.backend.common.exception.ErrorResponseWriter;

/** Lỗi quyền và CSRF ở security filter, trả cùng schema JSON với lỗi MVC. */
@Component
@RequiredArgsConstructor
public class ApiAccessDeniedHandler implements AccessDeniedHandler {
    private final ErrorResponseWriter errors;

    @Override
    public void handle(
            HttpServletRequest request,
            HttpServletResponse response,
            AccessDeniedException exception
    ) throws IOException {
        if (exception instanceof CsrfException) {
            errors.write(
                request,
                response,
                HttpStatus.FORBIDDEN,
                "CSRF_INVALID",
                "Thiếu hoặc sai CSRF token."
            );
            return;
        }

        errors.write(
            request,
            response,
            HttpStatus.FORBIDDEN,
            "ACCESS_DENIED",
            "Bạn không có quyền thực hiện thao tác này."
        );
    }
}
