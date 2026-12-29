package vn.datsan.backend.search.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.common.exception.ApiException;
import vn.datsan.backend.common.exception.ResourceNotFoundException;
import vn.datsan.backend.common.web.PageParams;
import vn.datsan.backend.common.web.PageResponse;
import vn.datsan.backend.search.dto.GeoPoint;
import vn.datsan.backend.search.dto.OpeningHourResponse;
import vn.datsan.backend.search.dto.SportResponse;
import vn.datsan.backend.search.dto.VenueCourtResponse;
import vn.datsan.backend.search.dto.VenueDetailResponse;
import vn.datsan.backend.search.dto.VenueOwnerResponse;
import vn.datsan.backend.search.dto.VenueSearchCriteria;
import vn.datsan.backend.search.dto.VenueSummaryResponse;
import vn.datsan.backend.search.repository.VenueSearchRepository;
import vn.datsan.backend.search.repository.VenueSearchRepository.CourtRow;
import vn.datsan.backend.search.repository.VenueSearchRepository.HoursRow;
import vn.datsan.backend.search.repository.VenueSearchRepository.VenueInfo;
import vn.datsan.backend.search.repository.VenueSearchRepository.VenueRow;

/**
 * UC-01: tra cứu sân công khai. Không trả lịch trống (Q09).
 *
 * <p>Dữ liệu chưa có trong cơ sở dữ liệu thì trả giá trị rỗng: tiện ích, cờ nổi bật và bảng giá
 * ({@code minPricePerHour = 0}, {@code priceTable} rỗng).
 */
@Service
@RequiredArgsConstructor
public class VenueSearchService {
    public static final Set<String> SORT_FIELDS = Set.of("ratingAverage", "minPricePerHour", "distance");
    public static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.DESC, "ratingAverage");

    private static final int MAX_QUERY_LENGTH = 100;
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    private final VenueSearchRepository venues;

    @Transactional(readOnly = true)
    public PageResponse<VenueSummaryResponse> search(VenueSearchCriteria raw, Pageable page) {
        VenueSearchCriteria criteria = validate(raw);
        if (page.getSort().getOrderFor("distance") != null && !criteria.hasLocation()) {
            throw invalidQuery("Sắp xếp theo khoảng cách cần gửi kèm vị trí (lat, lng).");
        }

        List<VenueRow> rows = venues.search(criteria, page);
        List<UUID> ids = rows.stream().map(VenueRow::id).toList();
        Map<UUID, List<SportResponse>> sports = venues.sportsOf(ids);
        Map<UUID, List<String>> images = venues.imageUrlsOf(ids);
        List<VenueSummaryResponse> items = rows.stream()
                .map(row -> summary(row, sports.getOrDefault(row.id(), List.of()),
                        images.getOrDefault(row.id(), List.of())))
                .toList();
        return PageResponse.of(items, page.getPageNumber(), page.getPageSize(), venues.count(criteria));
    }

    @Transactional(readOnly = true)
    public VenueDetailResponse detail(UUID venueId) {
        VenueRow row = venues.findPublic(venueId).orElseThrow(VenueSearchService::venueNotFound);
        VenueInfo info = venues.findInfo(venueId).orElseThrow(VenueSearchService::venueNotFound);
        List<CourtRow> courts = venues.activeCourts(venueId);
        Map<UUID, List<OpeningHourResponse>> hours = venues.openingHours(courts.stream().map(CourtRow::id).toList())
                .stream()
                .collect(Collectors.groupingBy(HoursRow::courtId,
                        Collectors.mapping(VenueSearchService::openingHour, Collectors.toList())));
        List<String> images = venues.imageUrlsOf(List.of(venueId)).getOrDefault(venueId, List.of());
        VenueSummaryResponse summary = summary(row,
                venues.sportsOf(List.of(venueId)).getOrDefault(venueId, List.of()), images);

        return new VenueDetailResponse(
                summary.id(), summary.name(), summary.address(), summary.district(), summary.sports(),
                summary.coverImageUrl(), summary.ratingAverage(), summary.ratingCount(), summary.minPricePerHour(),
                summary.location(), summary.featured(), summary.distanceKm(),
                info.description() == null ? "" : info.description(),
                images,
                List.of(),
                courts.stream()
                        .map(court -> new VenueCourtResponse(court.id(), court.name(), court.sportId(),
                                court.sportName(), hours.getOrDefault(court.id(), List.of())))
                        .toList(),
                List.of(),
                new VenueOwnerResponse(info.ownerName(), info.contactPhone()),
                info.createdAt());
    }

    /** Cho module review: danh sách đánh giá chỉ có ở địa điểm đang công khai. */
    @Transactional(readOnly = true)
    public void requirePublicVenue(UUID venueId) {
        if (!venues.existsPublic(venueId)) {
            throw venueNotFound();
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<SportResponse> sports(int page, int size) {
        Pageable pageable = PageParams.of(page, size);
        return PageResponse.of(venues.sports(pageable), page, size, venues.countSports());
    }

    private static VenueSummaryResponse summary(VenueRow row, List<SportResponse> sports, List<String> images) {
        GeoPoint location = row.latitude() == null || row.longitude() == null
                ? null
                : new GeoPoint(row.latitude().doubleValue(), row.longitude().doubleValue());
        BigDecimal distanceKm = row.distanceKm() == null
                ? null
                : BigDecimal.valueOf(row.distanceKm()).setScale(1, RoundingMode.HALF_UP);
        BigDecimal rating = row.ratingAverage() == null
                ? null
                : row.ratingAverage().setScale(1, RoundingMode.HALF_UP);
        return new VenueSummaryResponse(row.id(), row.name(), row.address(), row.district(), sports,
                images.isEmpty() ? null : images.getFirst(), rating, row.ratingCount(), row.minPricePerHour(),
                location, false, distanceKm);
    }

    private static OpeningHourResponse openingHour(HoursRow row) {
        return new OpeningHourResponse(row.weekday(), row.opensAt().format(HH_MM), row.closesAt().format(HH_MM),
                row.closed());
    }

    private static VenueSearchCriteria validate(VenueSearchCriteria c) {
        String q = blankToNull(c.q());
        if (q != null && q.length() > MAX_QUERY_LENGTH) {
            throw invalidQuery("Từ khóa tìm kiếm tối đa " + MAX_QUERY_LENGTH + " ký tự.");
        }
        if ((c.minPrice() != null && c.minPrice() < 0) || (c.maxPrice() != null && c.maxPrice() < 0)
                || (c.minPrice() != null && c.maxPrice() != null && c.minPrice() > c.maxPrice())) {
            throw invalidQuery("Khoảng giá không hợp lệ.");
        }
        if (c.minRating() != null
                && (c.minRating().signum() < 0 || c.minRating().compareTo(BigDecimal.valueOf(5)) > 0)) {
            throw invalidQuery("Số sao tối thiểu phải từ 0 đến 5.");
        }
        if ((c.lat() == null) != (c.lng() == null)
                || (c.lat() != null && (Math.abs(c.lat()) > 90 || Math.abs(c.lng()) > 180
                        || c.lat().isNaN() || c.lng().isNaN()))) {
            throw invalidQuery("Vị trí (lat, lng) không hợp lệ.");
        }
        return new VenueSearchCriteria(q, c.sportId(), blankToNull(c.district()), c.minPrice(), c.maxPrice(),
                c.minRating(), c.featured(), c.lat(), c.lng());
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static ApiException invalidQuery(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_QUERY_PARAMETER", message);
    }

    private static ResourceNotFoundException venueNotFound() {
        return new ResourceNotFoundException("Không tìm thấy sân.");
    }
}
