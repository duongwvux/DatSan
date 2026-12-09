package vn.datsan.backend.admin.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import vn.datsan.backend.user.entity.User;
import vn.datsan.backend.user.entity.UserStatus;

public record AdminUserResponse(
        UUID id,
        String accountCode,
        String fullName,
        String email,
        String phone,
        List<String> roles,
        UserStatus status,
        String lockReason,
        Instant lockedAt,
        Instant createdAt
) {
    public static AdminUserResponse from(User user) {
        List<String> roleLabels = user.getRoles().stream()
                .sorted()
                .map(Enum::name)
                .toList();
        return new AdminUserResponse(
                user.getId(),
                user.getAccountCode() != null ? user.getAccountCode() : "",
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                roleLabels,
                user.getStatus(),
                user.getLockReason(),
                user.getLockedAt(),
                user.getCreatedAt()
        );
    }
}
