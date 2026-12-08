package vn.datsan.backend.search.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** GET /venues/{id}: các trường của {@link VenueSummaryResponse} và thông tin chi tiết. Không có lịch trống (Q09). */
public record VenueDetailResponse(
        UUID id,
        String name,
        String address,
        String district,
        List<SportResponse> sports,
        String coverImageUrl,
        BigDecimal ratingAverage,
        long ratingCount,
        long minPricePerHour,
        GeoPoint location,
        boolean featured,
        BigDecimal distanceKm,
        String description,
        List<String> imageUrls,
        List<String> amenities,
        List<VenueCourtResponse> courts,
        List<PriceTableRow> priceTable,
        VenueOwnerResponse owner,
        Instant createdAt
) {
}
