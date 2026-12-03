package vn.datsan.backend.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Lỗi nghiệp vụ có HTTP status và mã lỗi cụ thể theo hợp đồng lỗi chung.
 * Dùng cho mọi lỗi dự kiến không phải lỗi validation theo field.
 */
public class ApiException extends RuntimeException {
    private final HttpStatus status;
    private final String code;
    private final Long retryAfterSeconds;

    public ApiException(HttpStatus status, String code, String message) {
        this(status, code, message, null);
    }

    public ApiException(
            HttpStatus status,
            String code,
            String message,
            Long retryAfterSeconds
    ) {
        super(message);
        this.status = status;
        this.code = code;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    /** Số giây cho header Retry-After; null nếu không áp dụng. */
    public Long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
