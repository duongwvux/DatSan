package vn.datsan.backend.venue.controller;

import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import vn.datsan.backend.venue.dto.OwnerVenueResponse;
import vn.datsan.backend.venue.dto.UpdateOwnerVenueRequest;
import vn.datsan.backend.venue.dto.UpdatePayoutAccountRequest;
import vn.datsan.backend.venue.service.OwnerVenueService;

/** UC-10: Quản lý địa điểm và tài khoản nhận tiền của chủ sân. */
@RestController
@RequestMapping("/api/v1/owner/venue")
@PreAuthorize("hasRole('OWNER')")
@RequiredArgsConstructor
public class OwnerVenueController {
    private final OwnerVenueService venues;

    @GetMapping
    public OwnerVenueResponse get(@AuthenticationPrincipal Jwt jwt) {
        return venues.getMyVenue(UUID.fromString(jwt.getSubject()));
    }

    @PatchMapping
    public OwnerVenueResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdateOwnerVenueRequest request
    ) {
        return venues.updateMyVenue(UUID.fromString(jwt.getSubject()), request);
    }

    @PutMapping("/payout-account")
    public OwnerVenueResponse setPayoutAccount(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdatePayoutAccountRequest request
    ) {
        return venues.setPayoutAccount(UUID.fromString(jwt.getSubject()), request);
    }
}
