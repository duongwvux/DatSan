package vn.datsan.backend.booking.controller;

import java.time.LocalDate;
import java.util.UUID;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.JsonNode;
import vn.datsan.backend.booking.dto.OwnerBookingRequests.*;
import vn.datsan.backend.booking.entity.BookingStatus;
import vn.datsan.backend.booking.entity.BookingType;
import vn.datsan.backend.booking.service.OwnerBookingService;
import vn.datsan.backend.booking.service.OwnerBookingViews;
import vn.datsan.backend.common.web.PageResponse;

@RestController
@RequestMapping("/api/v1/owner")
@PreAuthorize("hasRole('OWNER')")
@RequiredArgsConstructor
public class OwnerBookingController {
    private final OwnerBookingService bookings;
    private final OwnerBookingViews views;

    @GetMapping("/bookings")
    public PageResponse<JsonNode> list(@AuthenticationPrincipal Jwt jwt, @RequestParam(required=false) BookingStatus status,
            @RequestParam(required=false) BookingType type, @RequestParam(required=false) LocalDate from,
            @RequestParam(required=false) LocalDate to, @RequestParam(defaultValue="0") int page,
            @RequestParam(defaultValue="20") int size) {
        return views.list(owner(jwt), status, type, from, to, page, size);
    }

    @PostMapping("/guest-bookings")
    @ResponseStatus(HttpStatus.CREATED)
    public JsonNode create(@AuthenticationPrincipal Jwt jwt, @RequestHeader(value="Idempotency-Key",required=false) UUID key,
                           @Valid @RequestBody CreateGuest request) {
        return bookings.createGuest(owner(jwt), key, request);
    }

    @PostMapping("/bookings/{id}/approvals")
    public JsonNode approve(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return bookings.approve(owner(jwt), id);
    }

    @PostMapping("/bookings/{id}/rejections")
    public JsonNode reject(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody Reason request) {
        return bookings.reject(owner(jwt), id, request.reason());
    }

    @PostMapping("/bookings/{id}/cancellations")
    public JsonNode cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody Cancel request,
                           @RequestHeader(value="Idempotency-Key", required=false) UUID key) {
        return bookings.cancel(owner(jwt), id, key, request);
    }

    @PostMapping("/bookings/{id}/results")
    public JsonNode result(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody Result request) {
        return bookings.result(owner(jwt), id, request);
    }

    @PutMapping("/bookings/{id}/receipt")
    public JsonNode receipt(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody Receipt request) {
        return bookings.receipt(owner(jwt), id, request.actualReceived());
    }

    private static UUID owner(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
