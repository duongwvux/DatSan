package vn.datsan.backend.offer.service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.common.exception.ResourceNotFoundException;
import vn.datsan.backend.common.web.PageParams;
import vn.datsan.backend.common.web.PageResponse;
import vn.datsan.backend.notification.entity.NotificationType;
import vn.datsan.backend.notification.service.NotificationService;
import vn.datsan.backend.offer.dto.AnnouncementResponse;
import vn.datsan.backend.offer.dto.ContentDecisionRequest;
import vn.datsan.backend.offer.dto.CreateAnnouncementRequest;
import vn.datsan.backend.offer.entity.Announcement;
import vn.datsan.backend.offer.entity.ContentStatus;
import vn.datsan.backend.offer.repository.AnnouncementRepository;
import vn.datsan.backend.user.entity.FilePurpose;
import vn.datsan.backend.user.entity.StoredFile;
import vn.datsan.backend.user.service.UploadService;
import vn.datsan.backend.venue.entity.Venue;
import vn.datsan.backend.venue.repository.VenueRepository;
import vn.datsan.backend.venue.service.OwnerVenueService;

/**
 * UC-14/UC-19 phần thông báo, khuyến mãi: chủ sân gửi, quản trị viên duyệt; thông báo đã duyệt
 * hiện trên trang Nổi bật 3 tháng kể từ lúc duyệt (BR-VEN-03).
 */
@Service
@RequiredArgsConstructor
public class AnnouncementService {
    static final int VISIBLE_MONTHS = 3;

    private final AnnouncementRepository announcements;
    private final OwnerVenueService ownerVenues;
    private final VenueRepository venues;
    private final UploadService uploads;
    private final NotificationService notifications;
    private final Clock clock;

    /** Công khai: chỉ thông báo đã duyệt, còn hạn, của địa điểm đang hiển thị. */
    @Transactional(readOnly = true)
    public PageResponse<AnnouncementResponse> publicList(UUID venueId, int page, int size) {
        Pageable pageable = PageParams.of(page, size);
        Instant now = clock.instant();
        return toPage(venueId == null
            ? announcements.findVisible(now, pageable)
            : announcements.findVisibleByVenue(venueId, now, pageable));
    }

    @Transactional(readOnly = true)
    public PageResponse<AnnouncementResponse> ownerList(UUID ownerId, int page, int size) {
        Venue venue = ownerVenues.requireOwnedVenue(ownerId);
        return toPage(announcements.findByVenueId(venue.getId(),
            DiscountCodeService.pageOf(page, size, Sort.Direction.DESC)));
    }

    @Transactional
    public AnnouncementResponse create(UUID ownerId, CreateAnnouncementRequest request) {
        Venue venue = ownerVenues.requireOwnedVenue(ownerId);

        List<UUID> imageIds = new ArrayList<>(new LinkedHashSet<>(
            request.imageUploadIds() == null ? List.of() : request.imageUploadIds()
        ));
        for (int i = 0; i < imageIds.size(); i++) {
            uploads.requireOwnUpload(ownerId, imageIds.get(i), FilePurpose.ANNOUNCEMENT_IMAGE,
                "imageUploadIds[%d]".formatted(i));
        }

        Announcement saved = announcements.save(new Announcement(
            venue.getId(),
            ownerId,
            request.title().strip(),
            request.content().strip(),
            imageIds,
            now()
        ));

        notifications.notifyAdmins(
            NotificationType.SYSTEM,
            "Thông báo chờ duyệt",
            "%s gửi thông báo \"%s\".".formatted(venue.getName(), saved.getTitle()),            ContentDecisions.ADMIN_LINK,
            null
        );
        return toResponses(List.of(saved)).getFirst();
    }

    /** Mặc định chỉ lấy thông báo chờ duyệt, cũ nhất lên trước. */
    @Transactional(readOnly = true)
    public PageResponse<AnnouncementResponse> adminList(ContentStatus status, int page, int size) {
        ContentStatus filter = status == null ? ContentStatus.PENDING : status;
        Sort.Direction direction = filter == ContentStatus.PENDING ? Sort.Direction.ASC : Sort.Direction.DESC;
        return toPage(announcements.findByStatus(filter, DiscountCodeService.pageOf(page, size, direction)));
    }

    @Transactional
    public AnnouncementResponse decide(UUID adminId, UUID announcementId, ContentDecisionRequest request) {
        Announcement announcement = announcements.findForUpdateById(announcementId)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông báo."));
        ContentDecisions.requirePending(announcement.getStatus());
        String reason = ContentDecisions.rejectionReason(request);

        Instant now = now();
        if (reason == null) {
            Instant visibleUntil = now.atZone(DiscountCodeService.ZONE).plusMonths(VISIBLE_MONTHS).toInstant();
            announcement.approve(adminId, now, visibleUntil);
        } else {
            announcement.reject(adminId, reason, now);
        }

        venues.findById(announcement.getVenueId()).ifPresent(venue -> notifications.notify(
            venue.getOwnerAccountId(),
            NotificationType.CONTENT_DECIDED,
            "Thông báo \"%s\" %s".formatted(ContentDecisions.excerpt(announcement.getTitle(), 150),
                ContentDecisions.verdict(request.decision())),
            reason != null ? "Lý do: " + reason : "Thông báo đã hiển thị trên trang Nổi bật trong 3 tháng.",
            ContentDecisions.OWNER_LINK,
            null
        ));
        return toResponses(List.of(announcement)).getFirst();
    }

    private PageResponse<AnnouncementResponse> toPage(Page<Announcement> page) {
        return new PageResponse<>(toResponses(page.getContent()), page.getNumber(), page.getSize(),
            page.getTotalElements(), page.getTotalPages());
    }

    /** Đọc theo lô ảnh và tên địa điểm để không truy vấn từng thông báo. */
    private List<AnnouncementResponse> toResponses(List<Announcement> content) {
        if (content.isEmpty()) {
            return List.of();
        }
        List<UUID> fileIds = content.stream().flatMap(a -> a.getImageFileIds().stream()).distinct().toList();
        Map<UUID, StoredFile> files = fileIds.isEmpty() ? Map.of()
            : uploads.findAll(fileIds).stream().collect(Collectors.toMap(StoredFile::getId, Function.identity()));
        Map<UUID, String> venueNames = venues.findAllById(content.stream()
                .map(Announcement::getVenueId).collect(Collectors.toSet()))
            .stream().collect(Collectors.toMap(Venue::getId, Venue::getName));

        return content.stream().map(a -> new AnnouncementResponse(
            a.getId(),
            a.getVenueId(),
            venueNames.getOrDefault(a.getVenueId(), ""),
            a.getTitle(),
            a.getBody(),
            a.getImageFileIds().stream()
                .map(files::get)
                .filter(Objects::nonNull)
                // Ảnh thông báo là tệp công khai; publicUrl() trả null nếu tệp bị đổi thành riêng tư.
                .map(StoredFile::publicUrl)
                .filter(Objects::nonNull)
                .toList(),
            a.getStatus(),
            a.getRejectionReason(),
            a.getCreatedAt(),
            a.getApprovedAt(),
            a.getVisibleUntil()
        )).toList();
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }
}
