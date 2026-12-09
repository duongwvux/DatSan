package vn.datsan.backend.venue.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

public record SetOpeningHoursRequest(
        @NotEmpty(message = "Danh sách giờ mở cửa không được trống.")
        List<@Valid CourtOpeningHourDto> openingHours
) {
}
