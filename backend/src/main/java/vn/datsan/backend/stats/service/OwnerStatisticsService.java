package vn.datsan.backend.stats.service;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.common.exception.ApiException;
import vn.datsan.backend.stats.dto.CommissionLineResponse;
import vn.datsan.backend.stats.dto.MonthlyCommissionResponse;
import vn.datsan.backend.stats.dto.OwnerStatisticsResponse;
import vn.datsan.backend.stats.dto.StatisticsGranularity;
import vn.datsan.backend.stats.dto.StatisticsPointResponse;
import vn.datsan.backend.stats.repository.OwnerStatisticsQueryRepository;
import vn.datsan.backend.stats.repository.OwnerStatisticsQueryRepository.BlockInterval;
import vn.datsan.backend.stats.repository.OwnerStatisticsQueryRepository.BookingFact;
import vn.datsan.backend.venue.entity.Court;
import vn.datsan.backend.venue.entity.CourtOpeningHour;
import vn.datsan.backend.venue.entity.Venue;
import vn.datsan.backend.venue.repository.CourtOpeningHourRepository;
import vn.datsan.backend.venue.repository.CourtRepository;
import vn.datsan.backend.venue.service.OwnerVenueService;

/** UC-16: Thống kê doanh thu, tiền thực nhận, hoàn tiền, hoa hồng 30% và tỷ lệ lấp đầy. */
@Service
@RequiredArgsConstructor
public class OwnerStatisticsService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final double COMMISSION_RATE = 0.30;
    private static final Set<String> REVENUE_STATUSES = Set.of("CONFIRMED", "COMPLETED", "NO_SHOW");
    private static final Set<String> SETTLED_STATUSES = Set.of("COMPLETED", "NO_SHOW");
    private static final Set<String> CANCELLED_STATUSES = Set.of("CANCELLED", "REFUNDED");
    private static final Set<String> HOLD_OR_EXPIRED = Set.of("HOLD", "PAYMENT_GRACE", "EXPIRED");

    private final OwnerVenueService ownerVenues;
    private final CourtRepository courts;
    private final CourtOpeningHourRepository openingHours;
    private final OwnerStatisticsQueryRepository queries;
    private final Clock clock;

    @Transactional(readOnly = true)
    public OwnerStatisticsResponse getStatistics(
            UUID ownerAccountId,
            LocalDate fromParam,
            LocalDate toParam,
            StatisticsGranularity granularityParam
    ) {
        Venue venue = ownerVenues.requireOwnedVenue(ownerAccountId);

        LocalDate today = LocalDate.now(clock.withZone(BUSINESS_ZONE));
        LocalDate to = toParam != null ? toParam : today;
        LocalDate from = fromParam != null ? fromParam : to.minusDays(29);
        StatisticsGranularity granularity = granularityParam != null ? granularityParam : StatisticsGranularity.DAY;

        if (from.isAfter(to)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_QUERY_PARAMETER",
                    "Ngày bắt đầu không được sau ngày kết thúc."
            );
        }

        Instant rangeStart = from.atStartOfDay(BUSINESS_ZONE).toInstant();
        Instant rangeEnd = to.plusDays(1).atStartOfDay(BUSINESS_ZONE).toInstant();

        List<BookingFact> inRange = queries.findVenueBookingsStartingIn(venue.getId(), rangeStart, rangeEnd);

        long totalInvoiced = 0;
        long actualReceived = 0;
        long refundedAmount = 0;
        int bookingCount = 0;
        int cancelledCount = 0;
        int nonHoldCount = 0;
        long usedMinutes = 0;

        Map<LocalDate, BucketAccumulator> buckets = initBuckets(from, to, granularity);

        for (BookingFact fact : inRange) {
            if (!HOLD_OR_EXPIRED.contains(fact.status())) {
                nonHoldCount++;
            }
            if (CANCELLED_STATUSES.contains(fact.status())) {
                cancelledCount++;
            }
            refundedAmount += fact.refundedAmount();

            if (REVENUE_STATUSES.contains(fact.status())) {
                bookingCount++;
                totalInvoiced += fact.invoicedTotal();
                usedMinutes += Duration.between(fact.startsAt(), fact.endsAt()).toMinutes();

                long settledReceived = SETTLED_STATUSES.contains(fact.status()) ? fact.actualReceived() : 0L;
                actualReceived += settledReceived;

                LocalDate localDay = fact.startsAt().atZone(BUSINESS_ZONE).toLocalDate();
                BucketAccumulator acc = buckets.get(bucketKey(localDay, granularity));
                if (acc != null) {
                    acc.invoicedAmount += fact.invoicedTotal();
                    acc.actualReceived += settledReceived;
                    acc.bookingCount++;
                }
            }
        }

        long sellableMinutes = computeSellableMinutes(venue.getId(), from, to, rangeStart, rangeEnd);
        double occupancyRate = sellableMinutes > 0
                ? Math.min(1.0, (double) usedMinutes / sellableMinutes)
                : 0.0;
        double cancellationRate = nonHoldCount > 0
                ? (double) cancelledCount / nonHoldCount
                : 0.0;

        long commissionDue = Math.round(actualReceived * COMMISSION_RATE);
        int pendingApprovalCount = queries.countPendingApprovalBookings(venue.getId());

        List<StatisticsPointResponse> series = buckets.entrySet().stream()
                .map(entry -> new StatisticsPointResponse(
                        entry.getKey(),
                        entry.getValue().invoicedAmount,
                        entry.getValue().actualReceived,
                        entry.getValue().bookingCount
                ))
                .toList();

        return new OwnerStatisticsResponse(
                from,
                to,
                granularity,
                totalInvoiced,
                actualReceived,
                refundedAmount,
                commissionDue,
                bookingCount,
                cancelledCount,
                cancellationRate,
                occupancyRate,
                pendingApprovalCount,
                series
        );
    }

    @Transactional(readOnly = true)
    public MonthlyCommissionResponse getMonthlyCommissions(UUID ownerAccountId, String monthParam) {
        Venue venue = ownerVenues.requireOwnedVenue(ownerAccountId);

        YearMonth month = parseMonthOrCurrent(monthParam);
        Instant monthStart = month.atDay(1).atStartOfDay(BUSINESS_ZONE).toInstant();
        Instant monthEnd = month.plusMonths(1).atDay(1).atStartOfDay(BUSINESS_ZONE).toInstant();

        List<BookingFact> settled = queries.findSettledBookingsEndingIn(venue.getId(), monthStart, monthEnd);

        List<CommissionLineResponse> lines = settled.stream()
                .map(fact -> new CommissionLineResponse(
                        fact.bookingId(),
                        fact.bookingCode(),
                        fact.bookingType(),
                        fact.status(),
                        fact.endsAt(),
                        fact.actualReceived(),
                        Math.round(fact.actualReceived() * COMMISSION_RATE)
                ))
                .toList();

        long totalReceived = lines.stream().mapToLong(CommissionLineResponse::actualReceived).sum();
        long totalCommission = Math.round(totalReceived * COMMISSION_RATE);

        return new MonthlyCommissionResponse(
                month.toString(),
                COMMISSION_RATE,
                totalReceived,
                totalCommission,
                lines
        );
    }

    private long computeSellableMinutes(
            UUID venueId,
            LocalDate from,
            LocalDate to,
            Instant rangeStart,
            Instant rangeEnd
    ) {
        List<Court> activeCourts = courts.findByVenueIdOrderByCourtNameAsc(venueId).stream()
                .filter(c -> !c.isHidden())
                .toList();
        if (activeCourts.isEmpty()) {
            return 0L;
        }

        List<UUID> courtIds = activeCourts.stream().map(Court::getId).toList();
        Map<UUID, Map<Integer, CourtOpeningHour>> hoursByCourtAndWeekday = openingHours
                .findByCourtIdInOrderByWeekdayAsc(courtIds).stream()
                .collect(Collectors.groupingBy(
                        CourtOpeningHour::getCourtId,
                        Collectors.toMap(h -> (int) h.getWeekday(), h -> h, (a, b) -> a)
                ));

        Map<UUID, List<BlockInterval>> blocksByCourt = queries
                .findActiveCourtBlocksOverlapping(venueId, rangeStart, rangeEnd).stream()
                .collect(Collectors.groupingBy(BlockInterval::courtId));

        long totalMinutes = 0;
        for (Court court : activeCourts) {
            Map<Integer, CourtOpeningHour> weekHours = hoursByCourtAndWeekday.getOrDefault(court.getId(), Map.of());
            List<BlockInterval> courtBlocks = blocksByCourt.getOrDefault(court.getId(), List.of());

            for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
                CourtOpeningHour hour = weekHours.get(day.getDayOfWeek().getValue());
                if (hour == null || hour.isClosed() || !hour.getOpensAt().isBefore(hour.getClosesAt())) {
                    continue;
                }
                Instant openAt = day.atTime(hour.getOpensAt()).atZone(BUSINESS_ZONE).toInstant();
                Instant closeAt = day.atTime(hour.getClosesAt()).atZone(BUSINESS_ZONE).toInstant();
                long dayMinutes = Duration.between(openAt, closeAt).toMinutes();

                long blockedMinutes = 0;
                for (BlockInterval block : courtBlocks) {
                    Instant overlapStart = block.startsAt().isAfter(openAt) ? block.startsAt() : openAt;
                    Instant overlapEnd = block.endsAt().isBefore(closeAt) ? block.endsAt() : closeAt;
                    if (overlapEnd.isAfter(overlapStart)) {
                        blockedMinutes += Duration.between(overlapStart, overlapEnd).toMinutes();
                    }
                }
                totalMinutes += Math.max(0L, dayMinutes - blockedMinutes);
            }
        }
        return totalMinutes;
    }

    private YearMonth parseMonthOrCurrent(String monthParam) {
        if (monthParam == null || monthParam.isBlank()) {
            return YearMonth.now(clock.withZone(BUSINESS_ZONE));
        }
        try {
            return YearMonth.parse(monthParam.trim());
        } catch (Exception ex) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_QUERY_PARAMETER",
                    "Tháng phải có định dạng YYYY-MM."
            );
        }
    }

    private static Map<LocalDate, BucketAccumulator> initBuckets(
            LocalDate from,
            LocalDate to,
            StatisticsGranularity granularity
    ) {
        Map<LocalDate, BucketAccumulator> map = new LinkedHashMap<>();
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            map.computeIfAbsent(bucketKey(day, granularity), ignored -> new BucketAccumulator());
        }
        return map;
    }

    private static LocalDate bucketKey(LocalDate day, StatisticsGranularity granularity) {
        return switch (granularity) {
            case DAY -> day;
            case WEEK -> day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MONTH -> day.withDayOfMonth(1);
        };
    }

    private static final class BucketAccumulator {
        long invoicedAmount;
        long actualReceived;
        int bookingCount;
    }
}
