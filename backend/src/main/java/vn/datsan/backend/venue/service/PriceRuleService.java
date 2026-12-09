package vn.datsan.backend.venue.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.common.exception.ApiException;
import vn.datsan.backend.common.exception.BusinessValidationException;
import vn.datsan.backend.common.exception.FieldErrorResponse;
import vn.datsan.backend.common.exception.ResourceNotFoundException;
import vn.datsan.backend.common.web.PageResponse;
import vn.datsan.backend.venue.dto.PriceRuleRequest;
import vn.datsan.backend.venue.dto.PriceRuleResponse;
import vn.datsan.backend.venue.dto.UpdatePriceRuleRequest;
import vn.datsan.backend.venue.entity.Court;
import vn.datsan.backend.venue.entity.CourtPriceRule;
import vn.datsan.backend.venue.entity.PriceRuleKind;
import vn.datsan.backend.venue.repository.CourtPriceRuleRepository;

/**
 * Quản lý bảng giá sân con và tính giá theo quy tắc Q10:
 * ngày lễ ({@code HOLIDAY}) > theo thứ ({@code WEEKDAY}) > mặc định ({@code DEFAULT}).
 */
@Service
@RequiredArgsConstructor
public class PriceRuleService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Duration SLOT = Duration.ofMinutes(30);

    private final OwnerCourtService ownerCourts;
    private final CourtPriceRuleRepository rules;
    private final Clock clock;

    public record SegmentPrice(Instant startAt, Instant endAt, PriceRuleKind appliedKind, long amountVnd) {
    }

    public record PriceQuote(long subtotalVnd, List<SegmentPrice> segments) {
    }

    @Transactional(readOnly = true)
    public PageResponse<PriceRuleResponse> list(UUID ownerAccountId, UUID courtId, Pageable pageable) {
        ownerCourts.requireOwnedCourt(ownerAccountId, courtId);
        Page<CourtPriceRule> page = rules.findByCourtIdOrderByStartMinuteAsc(courtId, pageable);
        return PageResponse.of(page, PriceRuleResponse::from);
    }

    @Transactional
    public PriceRuleResponse create(UUID ownerAccountId, UUID courtId, PriceRuleRequest request) {
        Court court = ownerCourts.requireOwnedCourt(ownerAccountId, courtId);

        int startMinute = parseStartMinute(request.startTime());
        int endMinute = parseEndMinute(request.endTime());
        validateRuleFields(request.kind(), request.daysOfWeek(), request.date(), startMinute, endMinute);
        checkNoConflict(court.getId(), null, request.kind(), request.daysOfWeek(), request.date(),
                startMinute, endMinute);

        CourtPriceRule saved = rules.save(new CourtPriceRule(
                court.getId(),
                request.kind(),
                request.daysOfWeek(),
                request.date(),
                startMinute,
                endMinute,
                request.pricePerHour(),
                clock.instant()
        ));
        return PriceRuleResponse.from(saved);
    }

    @Transactional
    public PriceRuleResponse update(UUID ownerAccountId, UUID ruleId, UpdatePriceRuleRequest request) {
        CourtPriceRule existing = rules.findById(ruleId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khoảng giá."));
        ownerCourts.requireOwnedCourt(ownerAccountId, existing.getCourtId());

        PriceRuleKind kind = request.kind() != null ? request.kind() : existing.getKind();
        Collection<Integer> days = request.daysOfWeek() != null ? request.daysOfWeek() : existing.getDaysOfWeek();
        LocalDate date = request.date() != null ? request.date() : existing.getHolidayDate();
        int startMinute = request.startTime() != null ? parseStartMinute(request.startTime()) : existing.resolvedStartMinute();
        int endMinute = request.endTime() != null ? parseEndMinute(request.endTime()) : existing.resolvedEndMinute();
        long pricePerHour = request.pricePerHour() != null ? request.pricePerHour() : existing.pricePerHourVnd();

        validateRuleFields(kind, days, date, startMinute, endMinute);
        checkNoConflict(existing.getCourtId(), existing.getId(), kind, days, date, startMinute, endMinute);

        existing.update(kind, days, date, startMinute, endMinute, pricePerHour, clock.instant());
        return PriceRuleResponse.from(existing);
    }

    @Transactional
    public void delete(UUID ownerAccountId, UUID ruleId) {
        CourtPriceRule existing = rules.findById(ruleId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khoảng giá."));
        ownerCourts.requireOwnedCourt(ownerAccountId, existing.getCourtId());
        rules.delete(existing);
    }

    /** Tính giá cho khoảng đặt [startAt, endAt) theo từng đoạn 30 phút theo ưu tiên Q10. */
    @Transactional(readOnly = true)
    public PriceQuote calculatePrice(UUID courtId, Instant startAt, Instant endAt) {
        if (startAt == null || endAt == null || !endAt.isAfter(startAt)) {
            throw new BusinessValidationException(List.of(
                    new FieldErrorResponse("endAt", "INVALID_DURATION", "Thời gian kết thúc phải sau thời gian bắt đầu.")
            ));
        }

        ZonedDateTime localStart = startAt.atZone(BUSINESS_ZONE);
        ZonedDateTime localEnd = endAt.atZone(BUSINESS_ZONE);
        LocalDate startDate = localStart.toLocalDate();
        LocalDate endExclusiveDate = localEnd.minusNanos(1).toLocalDate();

        if (!startDate.equals(endExclusiveDate)) {
            throw new BusinessValidationException(List.of(
                    new FieldErrorResponse("endAt", "INVALID_DURATION", "Một đơn không kéo dài qua ngày hôm sau.")
            ));
        }

        long totalMinutes = Duration.between(startAt, endAt).toMinutes();
        if (totalMinutes % 30 != 0 || totalMinutes < 60 || totalMinutes > 240) {
            throw new BusinessValidationException(List.of(
                    new FieldErrorResponse("endAt", "INVALID_DURATION",
                            "Thời lượng đặt phải từ 60 đến 240 phút, theo bước 30 phút.")
            ));
        }

        List<CourtPriceRule> courtRules = rules.findByCourtIdOrderByStartMinuteAsc(courtId);
        int weekday = startDate.getDayOfWeek().getValue();

        List<SegmentPrice> segments = new ArrayList<>();
        long total = 0;

        for (Instant cursor = startAt; cursor.isBefore(endAt); cursor = cursor.plus(SLOT)) {
            Instant segEnd = cursor.plus(SLOT);
            int segStartMin = minuteOfDay(cursor.atZone(BUSINESS_ZONE));
            int segEndMin = segStartMin + 30;

            CourtPriceRule matched = resolveRule(courtRules, startDate, weekday, segStartMin, segEndMin);
            if (matched == null) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "PRICE_NOT_CONFIGURED",
                        "Khung giờ này chưa được cấu hình giá."
                );
            }

            long segAmount = Math.round(matched.pricePerHourVnd() / 2.0);
            total += segAmount;
            segments.add(new SegmentPrice(cursor, segEnd, matched.getKind(), segAmount));
        }

        return new PriceQuote(total, segments);
    }

    private static CourtPriceRule resolveRule(
            List<CourtPriceRule> courtRules,
            LocalDate date,
            int weekday,
            int segStartMin,
            int segEndMin
    ) {
        for (CourtPriceRule rule : courtRules) {
            if (rule.getKind() == PriceRuleKind.HOLIDAY
                    && date.equals(rule.getHolidayDate())
                    && rule.coversSegment(segStartMin, segEndMin)) {
                return rule;
            }
        }
        for (CourtPriceRule rule : courtRules) {
            if (rule.getKind() == PriceRuleKind.WEEKDAY
                    && rule.getDaysOfWeek().contains(weekday)
                    && rule.coversSegment(segStartMin, segEndMin)) {
                return rule;
            }
        }
        for (CourtPriceRule rule : courtRules) {
            if (rule.getKind() == PriceRuleKind.DEFAULT
                    && rule.coversSegment(segStartMin, segEndMin)) {
                return rule;
            }
        }
        return null;
    }

    private void checkNoConflict(
            UUID courtId,
            UUID exceptId,
            PriceRuleKind kind,
            Collection<Integer> daysOfWeek,
            LocalDate holidayDate,
            int startMinute,
            int endMinute
    ) {
        List<CourtPriceRule> existing = rules.findByCourtIdOrderByStartMinuteAsc(courtId);
        for (CourtPriceRule other : existing) {
            if (other.getId().equals(exceptId) || other.getKind() != kind) {
                continue;
            }
            if (!other.overlapsTime(startMinute, endMinute)) {
                continue;
            }
            boolean conflicts = switch (kind) {
                case DEFAULT -> true;
                case WEEKDAY -> daysOfWeek != null && !Collections.disjoint(other.getDaysOfWeek(), daysOfWeek);
                case HOLIDAY -> holidayDate != null && holidayDate.equals(other.getHolidayDate());
            };
            if (conflicts) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "PRICE_RULE_CONFLICT",
                        "Khoảng giá chồng lấn với một khoảng giá cùng loại."
                );
            }
        }
    }

    private static void validateRuleFields(
            PriceRuleKind kind,
            Collection<Integer> daysOfWeek,
            LocalDate date,
            int startMinute,
            int endMinute
    ) {
        if (startMinute >= endMinute) {
            throw new BusinessValidationException(List.of(
                    new FieldErrorResponse("endTime", "INVALID_RANGE", "Giờ kết thúc phải sau giờ bắt đầu.")
            ));
        }
        if (kind == PriceRuleKind.WEEKDAY && (daysOfWeek == null || daysOfWeek.isEmpty())) {
            throw new BusinessValidationException(List.of(
                    new FieldErrorResponse("daysOfWeek", "REQUIRED", "Vui lòng chọn ít nhất một thứ trong tuần.")
            ));
        }
        if (kind == PriceRuleKind.HOLIDAY && date == null) {
            throw new BusinessValidationException(List.of(
                    new FieldErrorResponse("date", "REQUIRED", "Vui lòng chọn ngày lễ.")
            ));
        }
    }

    private static int parseStartMinute(String hhmm) {
        String[] parts = hhmm.split(":");
        return Integer.parseInt(parts[0]) * 60 + Integer.parseInt(parts[1]);
    }

    private static int parseEndMinute(String hhmm) {
        if ("24:00".equals(hhmm) || "00:00".equals(hhmm)) {
            return 1440;
        }
        String[] parts = hhmm.split(":");
        return Integer.parseInt(parts[0]) * 60 + Integer.parseInt(parts[1]);
    }

    private static int minuteOfDay(ZonedDateTime time) {
        return time.getHour() * 60 + time.getMinute();
    }
}
