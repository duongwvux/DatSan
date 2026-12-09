package vn.datsan.backend.stats.controller;

import java.time.LocalDate;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.stats.dto.MonthlyCommissionResponse;
import vn.datsan.backend.stats.dto.OwnerStatisticsResponse;
import vn.datsan.backend.stats.dto.StatisticsGranularity;
import vn.datsan.backend.stats.service.OwnerStatisticsService;

/** UC-16: Thống kê doanh thu và hoa hồng của chủ sân. */
@RestController
@RequestMapping("/api/v1/owner")
@PreAuthorize("hasRole('OWNER')")
@RequiredArgsConstructor
public class OwnerStatisticsController {
    private final OwnerStatisticsService statistics;

    @GetMapping("/statistics")
    public OwnerStatisticsResponse statistics(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "DAY") StatisticsGranularity granularity
    ) {
        return statistics.getStatistics(UUID.fromString(jwt.getSubject()), from, to, granularity);
    }

    @GetMapping("/commissions")
    public MonthlyCommissionResponse commissions(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) String month
    ) {
        return statistics.getMonthlyCommissions(UUID.fromString(jwt.getSubject()), month);
    }
}
