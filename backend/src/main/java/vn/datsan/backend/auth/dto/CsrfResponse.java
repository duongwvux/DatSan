package vn.datsan.backend.auth.dto;

/** Token CSRF để gửi lại qua header ở các POST xác thực bằng cookie. */
public record CsrfResponse(String headerName, String token) {
}
