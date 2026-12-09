package vn.datsan.backend.venue.dto;

import java.util.List;
import java.util.UUID;

public record CourtResponse(
        UUID id,
        UUID venueId,
        String name,
        UUID sportId,
        String sportName,
        boolean hidden,
        List<CourtOpeningHourDto> openingHours
) {
}
