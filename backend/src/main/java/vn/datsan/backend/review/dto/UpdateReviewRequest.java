package vn.datsan.backend.review.dto;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/** PATCH: field không gửi (hoặc null) thì giữ nguyên. Muốn bỏ nội dung thì gửi chuỗi rỗng. */
public record UpdateReviewRequest(
        @Min(value = 1, message = "Số sao từ 1 đến 5.")
        @Max(value = 5, message = "Số sao từ 1 đến 5.")
        Integer rating,

        @Size(max = 2000, message = "Nội dung tối đa 2000 ký tự.")
        String content,

        @Size(max = 5, message = "Tối đa 5 ảnh.")
        List<UUID> imageUploadIds
) {
}
