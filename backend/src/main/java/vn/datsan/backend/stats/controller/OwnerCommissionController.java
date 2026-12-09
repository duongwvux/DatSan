package vn.datsan.backend.stats.controller;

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
import vn.datsan.backend.stats.dto.CommissionStatementResponse;
import vn.datsan.backend.stats.dto.RemitStatementRequest;
import vn.datsan.backend.stats.service.OwnerCommissionService;

/** UC-16 (nên có): Sao kê và nộp phí hoa hồng theo tháng. */
@RestController
@RequestMapping("/api/v1/owner/commission-statements")
@PreAuthorize("hasRole('OWNER')")
@RequiredArgsConstructor
public class OwnerCommissionController {
    private final OwnerCommissionService commissions;

    @GetMapping
    public PageResponse<CommissionStatementResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "24") int size
    ) {
        return commissions.listStatements(UUID.fromString(jwt.getSubject()), PageParams.of(page, size));
    }

    @PostMapping("/{statementId}/remittances")
    public CommissionStatementResponse remit(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID statementId,
            @Valid @RequestBody RemitStatementRequest request
    ) {
        return commissions.remit(UUID.fromString(jwt.getSubject()), statementId, request);
    }
}
