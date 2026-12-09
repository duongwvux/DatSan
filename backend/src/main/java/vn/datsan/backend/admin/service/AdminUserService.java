package vn.datsan.backend.admin.service;

import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.admin.dto.AdminUserResponse;
import vn.datsan.backend.admin.dto.LockUserRequest;
import vn.datsan.backend.auth.service.SessionService;
import vn.datsan.backend.common.exception.ApiException;
import vn.datsan.backend.common.web.PageResponse;
import vn.datsan.backend.user.entity.User;
import vn.datsan.backend.user.service.UserAccountService;

/** UC-18: Quản trị viên tìm kiếm, khóa và mở khóa tài khoản người dùng. */
@Service
@RequiredArgsConstructor
public class AdminUserService {
    private final UserAccountService users;
    private final SessionService sessions;

    @Transactional(readOnly = true)
    public PageResponse<AdminUserResponse> list(String query, Pageable pageable) {
        return PageResponse.of(users.search(query, pageable), AdminUserResponse::from);
    }

    @Transactional
    public AdminUserResponse lock(UUID adminId, UUID targetUserId, LockUserRequest request) {
        if (adminId.equals(targetUserId)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "ACCESS_DENIED",
                    "Không thể tự khóa tài khoản của mình."
            );
        }
        User locked = users.lockAccount(targetUserId, request.reason().trim());
        sessions.revokeAllForUser(targetUserId, SessionService.REASON_ACCOUNT_LOCKED);
        return AdminUserResponse.from(locked);
    }

    @Transactional
    public void unlock(UUID targetUserId) {
        users.unlockAccount(targetUserId);
    }
}
