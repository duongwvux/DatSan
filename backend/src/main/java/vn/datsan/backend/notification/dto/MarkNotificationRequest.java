package vn.datsan.backend.notification.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

/** PATCH /notifications/{id} chỉ nhận {@code read: true} (mục 6.1). */
public record MarkNotificationRequest(
        @NotNull(message = "Thiếu trường read.")
        @AssertTrue(message = "Chỉ hỗ trợ đánh dấu đã đọc.")
        Boolean read
) {
}
