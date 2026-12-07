package vn.datsan.backend.common.web;

import java.util.Set;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;

import vn.datsan.backend.common.exception.ApiException;

/**
 * Kiểm tra tham số phân trang theo quy ước chung: {@code page} từ 0, {@code size} 1–100,
 * {@code sort=field,asc|desc} chỉ nhận trường trong danh sách cho phép. Sai thì trả 400.
 */
public final class PageParams {
    public static final int MAX_SIZE = 100;

    private PageParams() {
    }

    public static Pageable of(int page, int size) {
        return of(page, size, Sort.unsorted());
    }

    public static Pageable of(int page, int size, Sort sort) {
        if (page < 0 || size < 1 || size > MAX_SIZE) {
            throw invalid();
        }
        return PageRequest.of(page, size, sort);
    }

    /** Đọc {@code field,direction}; null hoặc rỗng thì dùng {@code fallback}. */
    public static Sort sort(String value, Set<String> allowedFields, Sort fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }

        String[] parts = value.split(",");
        String field = parts[0].trim();

        if (!allowedFields.contains(field) || parts.length > 2) {
            throw invalid();
        }

        Sort.Direction direction = Sort.Direction.ASC;

        if (parts.length == 2) {
            direction = Sort.Direction.fromOptionalString(parts[1].trim()).orElseThrow(PageParams::invalid);
        }

        return Sort.by(direction, field);
    }

    private static ApiException invalid() {
        return new ApiException(
            HttpStatus.BAD_REQUEST,
            "INVALID_QUERY_PARAMETER",
            "Tham số phân trang hoặc sắp xếp không hợp lệ."
        );
    }
}
