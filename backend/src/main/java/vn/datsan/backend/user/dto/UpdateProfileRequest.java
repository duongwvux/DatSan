package vn.datsan.backend.user.dto;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.Size;
import vn.datsan.backend.user.entity.Gender;

/**
 * PATCH /users/me (use-case-api.md mục 7.2). Trường bỏ trống (null) giữ nguyên giá trị cũ;
 * {@code contactAddress} rỗng thì xóa địa chỉ. Không có email, vai trò, trạng thái.
 */
public record UpdateProfileRequest(
    @Size(min = 2, max = 100)
    String fullName,

    Gender gender,

    LocalDate dateOfBirth,

    @Size(max = 255)
    String contactAddress,

    @Size(max = 30)
    String phone,

    UUID avatarUploadId
) {
}
