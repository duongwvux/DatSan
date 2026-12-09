package vn.datsan.backend.venue.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public record GeoPointDto(
        @NotNull(message = "Thiếu vĩ độ.")
        @DecimalMin(value = "-90.0", message = "Vĩ độ không hợp lệ.")
        @DecimalMax(value = "90.0", message = "Vĩ độ không hợp lệ.")
        BigDecimal lat,
        @NotNull(message = "Thiếu kinh độ.")
        @DecimalMin(value = "-180.0", message = "Kinh độ không hợp lệ.")
        @DecimalMax(value = "180.0", message = "Kinh độ không hợp lệ.")
        BigDecimal lng
) {
}
