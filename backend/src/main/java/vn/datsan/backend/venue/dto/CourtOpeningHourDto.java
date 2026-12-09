package vn.datsan.backend.venue.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record CourtOpeningHourDto(
        @Min(value = 1, message = "Thứ trong tuần từ 1 đến 7.")
        @Max(value = 7, message = "Thứ trong tuần từ 1 đến 7.")
        int dayOfWeek,
        @NotBlank(message = "Thiếu giờ mở cửa.")
        @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$", message = "Giờ mở cửa dạng HH:mm.")
        String openTime,
        @NotBlank(message = "Thiếu giờ đóng cửa.")
        @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$", message = "Giờ đóng cửa dạng HH:mm.")
        String closeTime,
        boolean closed
) {
}
