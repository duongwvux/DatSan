package vn.datsan.backend.review.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Một đánh giá như người xem trang sân thấy, cũng là response của POST/PATCH.
 *
 * @param imageUrls luôn rỗng cho tới khi backend có API tải tệp
 */
public record ReviewResponse(
        UUID id,
        UUID bookingId,
        UUID venueId,
        String authorName,
        String courtName,
        int rating,
        String content,
        List<String> imageUrls,
        Instant createdAt,
        Instant updatedAt,
        Instant editableUntil
) {
}
