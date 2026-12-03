package vn.datsan.backend.common.exception;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import vn.datsan.backend.common.web.TraceIdFilter;

/** Tạo body lỗi theo một schema duy nhất cho cả MVC và security filter. */
@Component
public class ErrorResponseFactory {

    public ErrorResponse create(
            String code,
            String message,
            HttpServletRequest request,
            List<FieldErrorResponse> errors
    ) {
        return new ErrorResponse(
                code,
                message,
                Instant.now(),
                // Chỉ lấy URI, không kèm query để token không lọt vào response.
                request.getRequestURI(),
                currentTraceId(),
                errors == null ? List.of() : errors
        );
    }

    public String currentTraceId() {
        String traceId = MDC.get(TraceIdFilter.MDC_KEY);

        // Dự phòng khi request không đi qua TraceIdFilter.
        if (traceId == null || traceId.isBlank()) {
            traceId = UUID.randomUUID().toString().replace("-", "");
        }

        return traceId;
    }
}
