package vn.datsan.backend.review.controller;

import java.net.URI;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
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
import vn.datsan.backend.review.dto.CreateReviewRequest;
import vn.datsan.backend.review.dto.ReviewResponse;
import vn.datsan.backend.review.dto.UpdateReviewRequest;
import vn.datsan.backend.review.service.ReviewService;

/** UC-08. Danh sách đánh giá của sân là công khai; viết và sửa cần đăng nhập. */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ReviewController {
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt");

    private final ReviewService reviews;

    @GetMapping("/venues/{venueId}/reviews")
    public PageResponse<ReviewResponse> listByVenue(
            @PathVariable UUID venueId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort
    ) {
        Sort order = PageParams.sort(sort, Set.of("createdAt", "rating"), NEWEST_FIRST);
        return reviews.listByVenue(venueId, PageParams.of(page, size, order));
    }

    @PostMapping("/bookings/{bookingId}/reviews")
    public ResponseEntity<ReviewResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID bookingId,
            @Valid @RequestBody CreateReviewRequest request
    ) {
        ReviewResponse created = reviews.create(userId(jwt), bookingId, request);
        return ResponseEntity.created(URI.create("/api/v1/reviews/" + created.id())).body(created);
    }

    @PatchMapping("/reviews/{reviewId}")
    public ReviewResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID reviewId,
            @Valid @RequestBody UpdateReviewRequest request
    ) {
        return reviews.update(userId(jwt), reviewId, request);
    }

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
