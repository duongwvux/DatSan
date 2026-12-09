package vn.datsan.backend.venue.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateCourtRequest(
        @NotBlank(message = "Vui lòng nhập tên sân con.")
        @Size(max = 150, message = "Tên sân con tối đa 150 ký tự.")
        String name,
        @NotNull(message = "Vui lòng chọn môn thể thao.")
        UUID sportId
) {
}
