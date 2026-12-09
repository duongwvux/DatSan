package vn.datsan.backend.venue.controller;

import java.net.URI;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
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
import vn.datsan.backend.venue.dto.PriceRuleRequest;
import vn.datsan.backend.venue.dto.PriceRuleResponse;
import vn.datsan.backend.venue.dto.UpdatePriceRuleRequest;
import vn.datsan.backend.venue.service.PriceRuleService;

/** UC-11: Quản lý bảng giá theo khung giờ, thứ trong tuần và ngày lễ (Q10). */
@RestController
@RequestMapping("/api/v1/owner")
@PreAuthorize("hasRole('OWNER')")
@RequiredArgsConstructor
public class PriceRuleController {
    private final PriceRuleService pricing;

    @GetMapping("/courts/{courtId}/price-rules")
    public PageResponse<PriceRuleResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID courtId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return pricing.list(UUID.fromString(jwt.getSubject()), courtId, PageParams.of(page, size));
    }

    @PostMapping("/courts/{courtId}/price-rules")
    public ResponseEntity<PriceRuleResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID courtId,
            @Valid @RequestBody PriceRuleRequest request
    ) {
        PriceRuleResponse created = pricing.create(UUID.fromString(jwt.getSubject()), courtId, request);
        return ResponseEntity
                .created(URI.create("/api/v1/owner/price-rules/" + created.id()))
                .body(created);
    }

    @PatchMapping("/price-rules/{ruleId}")
    public PriceRuleResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID ruleId,
            @Valid @RequestBody UpdatePriceRuleRequest request
    ) {
        return pricing.update(UUID.fromString(jwt.getSubject()), ruleId, request);
    }

    @DeleteMapping("/price-rules/{ruleId}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID ruleId
    ) {
        pricing.delete(UUID.fromString(jwt.getSubject()), ruleId);
        return ResponseEntity.noContent().build();
    }
}
