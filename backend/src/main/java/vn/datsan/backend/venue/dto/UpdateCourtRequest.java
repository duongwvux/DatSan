package vn.datsan.backend.venue.dto;

import java.util.UUID;

import jakarta.validation.constraints.Size;

public record UpdateCourtRequest(
        @Size(min = 1, max = 150, message = "Tên sân con từ 1 đến 150 ký tự.")
        String name,
        UUID sportId,
        Boolean hidden
) {
}
