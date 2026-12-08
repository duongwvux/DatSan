package vn.datsan.backend.search.controller;

import java.math.BigDecimal;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.common.web.PageParams;
import vn.datsan.backend.common.web.PageResponse;
import vn.datsan.backend.search.dto.SportResponse;
import vn.datsan.backend.search.dto.VenueDetailResponse;
import vn.datsan.backend.search.dto.VenueSearchCriteria;
import vn.datsan.backend.search.dto.VenueSummaryResponse;
import vn.datsan.backend.search.service.VenueSearchService;

/** UC-01: tra cứu sân, công khai cho cả khách chưa đăng nhập. */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class VenueSearchController {
    private final VenueSearchService search;

    /** Q21: lọc theo môn, khu vực, giá, số sao, nổi bật; sắp xếp theo số sao, giá hoặc khoảng cách. */
    @GetMapping("/venues")
    public PageResponse<VenueSummaryResponse> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) UUID sportId,
            @RequestParam(required = false) String district,
            @RequestParam(required = false) Long minPrice,
            @RequestParam(required = false) Long maxPrice,
            @RequestParam(required = false) BigDecimal minRating,
            @RequestParam(required = false) Boolean featured,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort
    ) {
        var criteria = new VenueSearchCriteria(q, sportId, district, minPrice, maxPrice, minRating, featured, lat, lng);
        var order = PageParams.sort(sort, VenueSearchService.SORT_FIELDS, VenueSearchService.DEFAULT_SORT);
        return search.search(criteria, PageParams.of(page, size, order));
    }

    @GetMapping("/venues/{venueId}")
    public VenueDetailResponse detail(@PathVariable UUID venueId) {
        return search.detail(venueId);
    }

    @GetMapping("/sports")
    public PageResponse<SportResponse> sports(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return search.sports(page, size);
    }
}
