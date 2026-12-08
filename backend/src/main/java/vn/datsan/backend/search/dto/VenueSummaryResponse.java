package vn.datsan.backend.search.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Một địa điểm trong kết quả GET /venues.
 *
 * @param ratingAverage  trung bình số sao, làm tròn 1 chữ số; null khi chưa có đánh giá
 * @param minPricePerHour giá thấp nhất mỗi giờ (VND); 0 khi địa điểm chưa có bảng giá
 * @param distanceKm     chỉ có khi request gửi kèm {@code lat}, {@code lng}
 */
public record VenueSummaryResponse(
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
        BigDecimal distanceKm
) {
}
