package vn.datsan.backend.report.controller;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import vn.datsan.backend.common.web.PageParams;
import vn.datsan.backend.common.web.PageResponse;
import vn.datsan.backend.report.dto.CreateReportRequest;
import vn.datsan.backend.report.dto.ReportResponse;
import vn.datsan.backend.report.service.ReportService;

/** UC-09: người dùng đã đăng nhập gửi và xem báo cáo/khiếu nại của mình. */
@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
public class ReportController {
    private final ReportService reports;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReportResponse create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateReportRequest request
    ) {
        return reports.create(UUID.fromString(jwt.getSubject()), request);
    }

    @GetMapping("/me")
    public PageResponse<ReportResponse> mine(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return reports.mine(UUID.fromString(jwt.getSubject()), PageParams.of(page, size));
    }
}
