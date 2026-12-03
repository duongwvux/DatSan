package vn.datsan.backend.user.dto;

import java.util.List;
import java.util.UUID;

import vn.datsan.backend.user.entity.Role;
import vn.datsan.backend.user.entity.User;

/** Hợp đồng GET /users/me theo Q17. */
public record CurrentUserResponse(
    UUID id,
    String fullName,
    String email,
    boolean emailVerified,
    String avatarUrl,
    List<Role> roles
) {
    public static CurrentUserResponse from(User user) {
        return new CurrentUserResponse(
            user.getId(),
            user.getFullName(),
            user.getEmail(),
            user.isEmailVerified(),
            user.getAvatarUrl(),
            user.getRoles().stream().sorted().toList()
        );
    }
}
