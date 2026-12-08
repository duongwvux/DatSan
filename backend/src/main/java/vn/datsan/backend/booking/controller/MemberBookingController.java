package vn.datsan.backend.booking.controller;

import java.net.URI;
import java.util.Map;
import java.util.UUID;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.JsonNode;
import vn.datsan.backend.booking.dto.CreateBookingRequest;
import vn.datsan.backend.booking.service.MemberBookingService;
import vn.datsan.backend.booking.service.BookingViews;
import vn.datsan.backend.common.web.PageResponse;
import vn.datsan.backend.common.exception.ApiException;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class MemberBookingController {
    private final MemberBookingService bookings;
    private final BookingViews views;

    @GetMapping("/bookings")
    @PreAuthorize("hasAnyRole('PLAYER','OWNER')")
    public PageResponse<JsonNode> list(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue="upcoming") String group, @RequestParam(defaultValue="0") int page,
            @RequestParam(defaultValue="20") int size) {
        return views.memberList(UUID.fromString(jwt.getSubject()), group, page, size);
    }

    @GetMapping("/bookings/{id}")
    @PreAuthorize("hasAnyRole('PLAYER','OWNER')")
    public JsonNode detail(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return views.memberDetail(UUID.fromString(jwt.getSubject()), id);
    }

    public record CancellationRequest(String reason) {}

    @PostMapping("/bookings/{id}/cancellations")
    @PreAuthorize("hasAnyRole('PLAYER','OWNER')")
    public JsonNode cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @RequestBody(required=false) CancellationRequest body) {
        return bookings.cancel(UUID.fromString(jwt.getSubject()), id, body == null ? null : body.reason());
    }

    @PostMapping("/booking-quotes")
    public Map<String,Object> quote(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateBookingRequest request) {
        return bookings.quote(UUID.fromString(jwt.getSubject()), request);
    }

    @PostMapping("/bookings")
    public ResponseEntity<JsonNode> create(@AuthenticationPrincipal Jwt jwt,
            @RequestHeader(value="Idempotency-Key",required=false) UUID key, @Valid @RequestBody CreateBookingRequest request) {
        if (key == null) throw new ApiException(HttpStatus.BAD_REQUEST,"VALIDATION_FAILED","Thiếu Idempotency-Key.");
        var result = bookings.create(UUID.fromString(jwt.getSubject()), key, request);
        return ResponseEntity.created(URI.create("/api/v1/bookings/" + result.get("id").asString())).body(result);
    }
}
