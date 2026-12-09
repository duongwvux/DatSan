package vn.datsan.backend.venue.dto;

import java.time.Instant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateBlockRequest(
        @NotNull(message = "Thiếu thời điểm bắt đầu.")
        Instant startAt,
        @NotNull(message = "Thiếu thời điểm kết thúc.")
        Instant endAt,
        @NotBlank(message = "Vui lòng nhập lý do.")
        @Size(max = 500, message = "Lý do tối đa 500 ký tự.")
        String reason
) {
}
