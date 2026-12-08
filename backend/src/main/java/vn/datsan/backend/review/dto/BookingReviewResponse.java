package vn.datsan.backend.review.dto;

import java.time.Instant;
import java.util.UUID;

/** Trường {@code review} trong BookingResponse của thành viên (module booking gọi ReviewService để lấy). */
public record BookingReviewResponse(
        UUID id,
        int rating,
        String content,
        Instant createdAt,
        Instant editableUntil
) {
}
