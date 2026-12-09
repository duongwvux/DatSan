package vn.datsan.backend.admin.controller;

import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import vn.datsan.backend.admin.dto.AdminUserResponse;
import vn.datsan.backend.admin.dto.LockUserRequest;
import vn.datsan.backend.admin.service.AdminUserService;
import vn.datsan.backend.common.web.PageParams;
import vn.datsan.backend.common.web.PageResponse;

/** UC-18: Quản trị viên tìm kiếm, khóa và mở khóa tài khoản người dùng. */
@RestController
@RequestMapping("/api/v1/admin/users")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminUserController {
    private static final Set<String> SORT_FIELDS = Set.of("createdAt", "fullName", "email");

    private final AdminUserService users;

    @GetMapping
    public PageResponse<AdminUserResponse> list(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort
    ) {
        Sort resolvedSort = PageParams.sort(sort, SORT_FIELDS, Sort.by(Sort.Direction.DESC, "createdAt"));
        return users.list(q, PageParams.of(page, size, resolvedSort));
    }

    @PostMapping("/{userId}/locks")
    public AdminUserResponse lock(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID userId,
            @Valid @RequestBody LockUserRequest request
    ) {
        return users.lock(UUID.fromString(jwt.getSubject()), userId, request);
    }

    @DeleteMapping("/{userId}/locks")
    public ResponseEntity<Void> unlock(@PathVariable UUID userId) {
        users.unlock(userId);
        return ResponseEntity.noContent().build();
    }
}
