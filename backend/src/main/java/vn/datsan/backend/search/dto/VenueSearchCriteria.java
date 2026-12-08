package vn.datsan.backend.search.dto;

import java.math.BigDecimal;
import java.util.UUID;

/** Bộ lọc của GET /venues (Q21). Mọi trường đều không bắt buộc. */
public record VenueSearchCriteria(
        String q,
        UUID sportId,
        String district,
        Long minPrice,
        Long maxPrice,
        BigDecimal minRating,
        Boolean featured,
        Double lat,
        Double lng
) {

    public boolean hasLocation() {
        return lat != null && lng != null;
    }
}
