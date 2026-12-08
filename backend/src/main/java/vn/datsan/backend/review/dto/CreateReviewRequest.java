package vn.datsan.backend.review.dto;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** UC-08: số sao nguyên 1–5, nội dung tối đa 2000 ký tự, tối đa 5 ảnh. */
public record CreateReviewRequest(
        @NotNull(message = "Hãy chọn số sao.")
        @Min(value = 1, message = "Số sao từ 1 đến 5.")
        @Max(value = 5, message = "Số sao từ 1 đến 5.")
        Integer rating,

        @Size(max = 2000, message = "Nội dung tối đa 2000 ký tự.")
        String content,

        @Size(max = 5, message = "Tối đa 5 ảnh.")
        List<UUID> imageUploadIds
) {
}
