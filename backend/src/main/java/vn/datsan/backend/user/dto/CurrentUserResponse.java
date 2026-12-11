package vn.datsan.backend.user.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import vn.datsan.backend.user.entity.Gender;
import vn.datsan.backend.user.entity.Role;
import vn.datsan.backend.user.entity.User;

/**
 * Hợp đồng GET/PATCH /users/me theo Q20, thêm ba trường hồ sơ Q03 để frontend điền sẵn
 * form sửa hồ sơ. Tài khoản Google chưa bổ sung thì các trường này là null.
 */
public record CurrentUserResponse(
    UUID id,
    String accountCode,
    String fullName,
    String email,
    boolean emailVerified,
    String phone,
    String avatarUrl,
    List<Role> roles,
    Gender gender,
    LocalDate dateOfBirth,
    String contactAddress
) {
    public static CurrentUserResponse from(User user) {
        return new CurrentUserResponse(
            user.getId(),
            user.getAccountCode(),
            user.getFullName(),
            user.getEmail(),
            user.isEmailVerified(),
            user.getPhone(),
            user.getAvatarUrl(),
            user.getRoles().stream().sorted().toList(),
            user.getGender(),
            user.getDateOfBirth(),
            user.getContactAddress()
        );
    }
}
