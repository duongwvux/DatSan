package vn.datsan.backend.venue.dto;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

public record UpdateOwnerVenueRequest(
        @Size(min = 1, max = 255, message = "Tên địa điểm tối đa 255 ký tự.")
        String name,
        @Size(min = 1, max = 1000, message = "Địa chỉ không hợp lệ.")
        String address,
        @Size(max = 100, message = "Quận/huyện tối đa 100 ký tự.")
        String district,
        @Size(max = 5000, message = "Mô tả tối đa 5000 ký tự.")
        String description,
        @Valid
        GeoPointDto location,
        List<@Size(max = 120, message = "Tên tiện ích tối đa 120 ký tự.") String> amenities,
        List<UUID> imageUploadIds
) {
}
