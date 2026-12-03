package vn.datsan.backend.auth.service;

import java.nio.charset.StandardCharsets;
import java.util.List;

import vn.datsan.backend.common.exception.BusinessValidationException;
import vn.datsan.backend.common.exception.FieldErrorResponse;

/**
 * Chính sách mật khẩu: tối thiểu 8 ký tự (F01), tối đa 72 byte UTF-8 vì BCrypt bỏ
 * qua phần vượt quá. Không trim và không cắt ngầm.
 */
public final class PasswordPolicy {
    public static final int MIN_CHARACTERS = 8;
    public static final int MAX_BYTES = 72;

    private PasswordPolicy() {
    }

    /** @param field tên field trong request để gắn vào lỗi validation */
    public static void validate(String password, String field) {
        int characters = password.codePointCount(0, password.length());
        int bytes = password.getBytes(StandardCharsets.UTF_8).length;

        if (characters < MIN_CHARACTERS) {
            throw invalid(field, "Mật khẩu phải có ít nhất 8 ký tự.");
        }

        if (bytes > MAX_BYTES) {
            throw invalid(field, "Mật khẩu quá dài (tối đa 72 byte UTF-8).");
        }
    }

    private static BusinessValidationException invalid(String field, String message) {
        return new BusinessValidationException(List.of(
            new FieldErrorResponse(field, "INVALID_SIZE", message)
        ));
    }
}
