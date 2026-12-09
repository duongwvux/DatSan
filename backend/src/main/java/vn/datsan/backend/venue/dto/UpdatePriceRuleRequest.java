package vn.datsan.backend.venue.dto;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import vn.datsan.backend.venue.entity.PriceRuleKind;

public record UpdatePriceRuleRequest(
        PriceRuleKind kind,
        List<@Min(1) @Max(7) Integer> daysOfWeek,
        LocalDate date,
        @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$", message = "Giờ bắt đầu dạng HH:mm.")
        String startTime,
        @Pattern(regexp = "^(([01]\\d|2[0-3]):[0-5]\\d|24:00)$", message = "Giờ kết thúc dạng HH:mm.")
        String endTime,
        @Positive(message = "Giá phải lớn hơn 0.")
        Long pricePerHour
) {
}
