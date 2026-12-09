package vn.datsan.backend.admin.controller;

import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import vn.datsan.backend.admin.dto.AdminOwnerApplicationResponse;
import vn.datsan.backend.admin.dto.OwnerApplicationDecisionRequest;
import vn.datsan.backend.admin.entity.OwnerApplicationStatus;
import vn.datsan.backend.admin.service.AdminOwnerApplicationService;
import vn.datsan.backend.common.web.PageParams;
import vn.datsan.backend.common.web.PageResponse;

/** UC-17: Quản trị viên xem và xét duyệt hồ sơ chủ sân. */
@RestController
@RequestMapping("/api/v1/admin/owner-applications")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminOwnerApplicationController {
    private final AdminOwnerApplicationService applications;

    @GetMapping
    public PageResponse<AdminOwnerApplicationResponse> list(
            @RequestParam(required = false) OwnerApplicationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return applications.list(status, PageParams.of(page, size));
    }

    @GetMapping("/{applicationId}")
    public AdminOwnerApplicationResponse get(@PathVariable UUID applicationId) {
        return applications.get(applicationId);
    }

    @PostMapping("/{applicationId}/decisions")
    public AdminOwnerApplicationResponse decide(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID applicationId,
            @Valid @RequestBody OwnerApplicationDecisionRequest request
    ) {
        return applications.decide(UUID.fromString(jwt.getSubject()), applicationId, request);
    }
}
