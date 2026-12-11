package vn.datsan.backend.offer.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.common.exception.BusinessValidationException;
import vn.datsan.backend.common.exception.FieldErrorResponse;
import vn.datsan.backend.common.exception.ResourceNotFoundException;
import vn.datsan.backend.common.web.PageParams;
import vn.datsan.backend.common.web.PageResponse;
import vn.datsan.backend.notification.entity.NotificationType;
import vn.datsan.backend.notification.service.NotificationService;
import vn.datsan.backend.offer.dto.ContentDecisionRequest;
import vn.datsan.backend.offer.dto.CreateDiscountCodeRequest;
import vn.datsan.backend.offer.dto.DiscountCodeResponse;
import vn.datsan.backend.offer.entity.ContentStatus;
import vn.datsan.backend.offer.entity.DiscountCode;
import vn.datsan.backend.offer.repository.DiscountCodeRepository;
import vn.datsan.backend.venue.entity.Court;
import vn.datsan.backend.venue.entity.Venue;
import vn.datsan.backend.venue.repository.CourtRepository;
import vn.datsan.backend.venue.repository.VenueRepository;
import vn.datsan.backend.venue.service.OwnerVenueService;

/**
 * UC-14/UC-19 phần mã giảm giá: chủ sân đăng ký mã cho các sân của mình, quản trị viên duyệt.
 * Mã chỉ áp dụng khi đã duyệt và còn hạn (BR-VEN-02); việc áp mã khi đặt sân do {@code PricingService} làm.
 */
@Service
@RequiredArgsConstructor
public class DiscountCodeService {
    /** Ngày hiệu lực của mã tính theo giờ Việt Nam. */
    static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final DiscountCodeRepository codes;
    private final OwnerVenueService ownerVenues;
    private final VenueRepository venues;
    private final CourtRepository courts;
    private final NotificationService notifications;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PageResponse<DiscountCodeResponse> ownerList(UUID ownerId, int page, int size) {
        Venue venue = ownerVenues.requireOwnedVenue(ownerId);
        return toPage(codes.findByVenueId(venue.getId(), pageOf(page, size, Sort.Direction.DESC)));
    }

    @Transactional
    public DiscountCodeResponse create(UUID ownerId, CreateDiscountCodeRequest request) {
        Venue venue = ownerVenues.requireOwnedVenue(ownerId);
        List<FieldErrorResponse> errors = new ArrayList<>();

        String code = request.code().strip().toUpperCase(Locale.ROOT);
        if (codes.existsByCode(code)) {
            errors.add(duplicateCode());
        }

        Set<UUID> courtIds = new LinkedHashSet<>(request.courtIds());
        long ownCourts = courts.findAllById(courtIds).stream()
            .filter(court -> venue.getId().equals(court.getVenueId()))
            .count();
        if (ownCourts != courtIds.size()) {
            errors.add(new FieldErrorResponse("courtIds", "RESOURCE_NOT_FOUND",
                "Chỉ chọn được sân thuộc địa điểm của bạn."));
        }

        LocalDate today = LocalDate.now(clock.withZone(ZONE));
        if (request.validFrom().isAfter(request.validTo())) {
            errors.add(new FieldErrorResponse("validTo", "INVALID_RANGE",
                "Ngày kết thúc phải từ ngày bắt đầu trở đi."));
        } else if (request.validTo().isBefore(today)) {
            errors.add(new FieldErrorResponse("validTo", "IN_PAST", "Ngày kết thúc đã qua."));
        }

        if (!errors.isEmpty()) {
            throw new BusinessValidationException(errors);
        }

        DiscountCode saved;
        try {
            saved = codes.saveAndFlush(new DiscountCode(
                venue.getId(),
                code,
                BigDecimal.valueOf(request.percentOff()),
                startOf(request.validFrom()),
                startOf(request.validTo().plusDays(1)),
                courtIds,
                now()
            ));
        } catch (DataIntegrityViolationException raced) {
            // Hai chủ sân gửi cùng một mã song song: ràng buộc UNIQUE(code) chặn request sau.
            throw new BusinessValidationException(List.of(duplicateCode()));
        }

        notifications.notifyAdmins(
            NotificationType.SYSTEM,
            "Mã giảm giá chờ duyệt",
            "%s đăng ký mã %s giảm %d%%.".formatted(venue.getName(), code, request.percentOff()),
            ContentDecisions.ADMIN_LINK,
            null
        );
        return toResponses(List.of(saved)).getFirst();
    }

    /** Mặc định chỉ lấy mã chờ duyệt, cũ nhất lên trước để duyệt theo thứ tự gửi. */
    @Transactional(readOnly = true)
    public PageResponse<DiscountCodeResponse> adminList(ContentStatus status, int page, int size) {
        ContentStatus filter = status == null ? ContentStatus.PENDING : status;
        Sort.Direction direction = filter == ContentStatus.PENDING ? Sort.Direction.ASC : Sort.Direction.DESC;
        return toPage(codes.findByStatus(filter, pageOf(page, size, direction)));
    }

    @Transactional
    public DiscountCodeResponse decide(UUID adminId, UUID codeId, ContentDecisionRequest request) {
        DiscountCode code = codes.findForUpdateById(codeId)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy mã giảm giá."));
        ContentDecisions.requirePending(code.getStatus());
        String reason = ContentDecisions.rejectionReason(request);

        if (reason == null) {
            code.approve(adminId, now());
        } else {
            code.reject(adminId, reason, now());
        }

        venues.findById(code.getVenueId()).ifPresent(venue -> notifications.notify(
            venue.getOwnerAccountId(),
            NotificationType.CONTENT_DECIDED,
            "Mã %s %s".formatted(code.getCode(), ContentDecisions.verdict(request.decision())),
            reason != null ? "Lý do: " + reason : "Mã đã áp dụng được khi đặt sân trong thời gian hiệu lực.",
            ContentDecisions.OWNER_LINK,
            null
        ));
        return toResponses(List.of(code)).getFirst();
    }

    private PageResponse<DiscountCodeResponse> toPage(Page<DiscountCode> page) {
        return new PageResponse<>(toResponses(page.getContent()), page.getNumber(), page.getSize(),
            page.getTotalElements(), page.getTotalPages());
    }

    /** Đọc theo lô tên sân và tên địa điểm để không truy vấn từng mã. */
    private List<DiscountCodeResponse> toResponses(List<DiscountCode> content) {
        if (content.isEmpty()) {
            return List.of();
        }
        Map<UUID, Court> courtMap = courts.findAllById(content.stream()
                .flatMap(code -> code.getCourtIds().stream()).collect(Collectors.toSet()))
            .stream().collect(Collectors.toMap(Court::getId, Function.identity()));
        Map<UUID, String> venueNames = venues.findAllById(content.stream()
                .map(DiscountCode::getVenueId).collect(Collectors.toSet()))
            .stream().collect(Collectors.toMap(Venue::getId, Venue::getName));

        return content.stream().map(code -> {
            List<Court> codeCourts = code.getCourtIds().stream()
                .map(courtMap::get)
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing(Court::getCourtName))
                .toList();
            return new DiscountCodeResponse(
                code.getId(),
                code.getCode(),
                codeCourts.stream().map(Court::getId).toList(),
                codeCourts.stream().map(Court::getCourtName).toList(),
                code.getValidFrom().atZone(ZONE).toLocalDate(),
                // valid_until là mốc loại trừ: ngày cuối còn hiệu lực là ngày ngay trước đó.
                code.getValidUntil().minusNanos(1).atZone(ZONE).toLocalDate(),
                code.getDiscountPercent().intValue(),
                code.getStatus(),
                code.getRejectionReason(),
                venueNames.getOrDefault(code.getVenueId(), ""),
                code.getCreatedAt()
            );
        }).toList();
    }

    static Pageable pageOf(int page, int size, Sort.Direction direction) {
        Pageable checked = PageParams.of(page, size);
        return PageRequest.of(checked.getPageNumber(), checked.getPageSize(),
            Sort.by(direction, "createdAt").and(Sort.by("id")));
    }

    private static Instant startOf(LocalDate date) {
        return date.atStartOfDay(ZONE).toInstant();
    }

    /** Cơ sở dữ liệu lưu tới micro giây; cắt trước để response và entity khớp với bản đã lưu. */
    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private static FieldErrorResponse duplicateCode() {
        return new FieldErrorResponse("code", "DUPLICATE", "Mã này đã tồn tại.");
    }
}
