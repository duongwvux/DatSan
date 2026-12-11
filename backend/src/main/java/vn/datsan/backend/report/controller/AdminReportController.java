package vn.datsan.backend.report.controller;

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
import vn.datsan.backend.common.web.PageParams;
import vn.datsan.backend.common.web.PageResponse;
import vn.datsan.backend.report.dto.ReportResponse;
import vn.datsan.backend.report.dto.ResolveReportRequest;
import vn.datsan.backend.report.entity.ReportStatus;
import vn.datsan.backend.report.service.ReportService;

/** UC-20 phần báo cáo: quản trị viên xem và kết luận báo cáo. */
@RestController
@RequestMapping("/api/v1/admin/reports")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminReportController {
    private final ReportService reports;

    @GetMapping
    public PageResponse<ReportResponse> list(
            @RequestParam(required = false) ReportStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return reports.adminList(status, PageParams.of(page, size));
    }

    @PostMapping("/{reportId}/resolutions")
    public ReportResponse resolve(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID reportId,
            @Valid @RequestBody ResolveReportRequest request
    ) {
        return reports.resolve(UUID.fromString(jwt.getSubject()), reportId, request.note());
    }
}
