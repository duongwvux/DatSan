package vn.datsan.backend.search.dto;

import java.util.List;
import java.util.UUID;

public record VenueCourtResponse(
        UUID id,
        String name,
        UUID sportId,
        String sportName,
        List<OpeningHourResponse> openingHours
) {
}
