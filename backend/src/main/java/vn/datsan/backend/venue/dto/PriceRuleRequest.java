package vn.datsan.backend.venue.dto;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import vn.datsan.backend.venue.entity.PriceRuleKind;

public record PriceRuleRequest(
        @NotNull(message = "Vui lòng chọn loại bảng giá.")
        PriceRuleKind kind,
        List<@Min(1) @Max(7) Integer> daysOfWeek,
        LocalDate date,
        @NotBlank(message = "Vui lòng nhập giờ bắt đầu.")
        @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$", message = "Giờ bắt đầu dạng HH:mm.")
        String startTime,
        @NotBlank(message = "Vui lòng nhập giờ kết thúc.")
        @Pattern(regexp = "^(([01]\\d|2[0-3]):[0-5]\\d|24:00)$", message = "Giờ kết thúc dạng HH:mm.")
        String endTime,
        @NotNull(message = "Vui lòng nhập giá mỗi giờ.")
        @Positive(message = "Giá phải lớn hơn 0.")
        Long pricePerHour
) {
}
