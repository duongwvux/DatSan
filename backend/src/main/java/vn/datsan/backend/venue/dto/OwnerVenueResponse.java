package vn.datsan.backend.venue.dto;

import java.util.List;
import java.util.UUID;

public record OwnerVenueResponse(
        UUID id,
        String name,
        String address,
        String district,
        String description,
        GeoPointDto location,
        List<String> amenities,
        List<ImageItem> images,
        PayoutAccountItem payoutAccount
) {
    public record ImageItem(UUID id, String url) {
    }

    public record PayoutAccountItem(
            String bankName,
            String accountNumberMasked,
            String accountHolder
    ) {
    }
}
