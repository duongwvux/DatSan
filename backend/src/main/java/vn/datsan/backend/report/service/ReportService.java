package vn.datsan.backend.report.service;

import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.booking.entity.Booking;
import vn.datsan.backend.booking.repository.BookingRepository;
import vn.datsan.backend.common.exception.ApiException;
import vn.datsan.backend.common.exception.BusinessValidationException;
import vn.datsan.backend.common.exception.FieldErrorResponse;
import vn.datsan.backend.common.exception.ResourceNotFoundException;
import vn.datsan.backend.common.web.PageResponse;
import vn.datsan.backend.notification.entity.NotificationType;
import vn.datsan.backend.notification.service.NotificationService;
import vn.datsan.backend.report.dto.CreateReportRequest;
import vn.datsan.backend.report.dto.ReportResponse;
import vn.datsan.backend.report.entity.Report;
import vn.datsan.backend.report.entity.ReportStatus;
import vn.datsan.backend.report.repository.ReportRepository;
import vn.datsan.backend.user.entity.FilePurpose;
import vn.datsan.backend.user.entity.StoredFile;
import vn.datsan.backend.user.entity.User;
import vn.datsan.backend.user.repository.UserRepository;
import vn.datsan.backend.user.service.UploadService;
import vn.datsan.backend.venue.repository.VenueRepository;

/** UC-09: gửi báo cáo/khiếu nại; UC-20 phần báo cáo: quản trị viên xử lý. */
@Service
@RequiredArgsConstructor
public class ReportService {
    private final ReportRepository reports;
    private final BookingRepository bookings;
    private final VenueRepository venues;
    private final UserRepository users;
    private final UploadService uploads;
    private final NotificationService notifications;
    private final Clock clock;

    @Transactional
    public ReportResponse create(UUID reporterId, CreateReportRequest request) {
        UUID bookingId = null;
        UUID venueId = null;

        if (request.relatedBookingId() != null) {
            Booking booking = bookings.findById(request.relatedBookingId())
                .filter(found -> isParticipant(reporterId, found))
                .orElseThrow(() -> new BusinessValidationException(List.of(new FieldErrorResponse(
                    "relatedBookingId", "RESOURCE_NOT_FOUND", "Không tìm thấy đơn đặt sân của bạn."
                ))));
            bookingId = booking.getId();
            venueId = booking.getCourt().getVenueId();
        }

        List<UUID> attachmentIds = new ArrayList<>(new LinkedHashSet<>(
            request.attachmentUploadIds() == null ? List.of() : request.attachmentUploadIds()
        ));
        for (int i = 0; i < attachmentIds.size(); i++) {
            uploads.requireOwnUpload(
                reporterId, attachmentIds.get(i), FilePurpose.REPORT_EVIDENCE, "attachmentUploadIds[%d]".formatted(i)
            );
        }

        Report report = reports.save(new Report(
            reporterId,
            bookingId,
            venueId,
            request.title().strip(),
            request.content().strip(),
            attachmentIds,
            clock.instant()
        ));

        notifications.notifyAdmins(
            NotificationType.SYSTEM,
            "Báo cáo mới",
            report.getTitle(),
            "/admin/reports",
            null
        );

        return toResponses(List.of(report), false).getFirst();
    }

    @Transactional(readOnly = true)
    public PageResponse<ReportResponse> mine(UUID reporterId, Pageable pageable) {
        return toPage(reports.findByReporterAccountIdOrderByCreatedAtDesc(reporterId, pageable), false);
    }

    @Transactional(readOnly = true)
    public PageResponse<ReportResponse> adminList(ReportStatus status, Pageable pageable) {
        Page<Report> page = status == null
            ? reports.findAllByOrderByCreatedAtDesc(pageable)
            : reports.findByStatusOrderByCreatedAtAsc(status, pageable);
        return toPage(page, true);
    }

    @Transactional
    public ReportResponse resolve(UUID adminId, UUID reportId, String note) {
        Report report = reports.findForUpdateById(reportId)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy báo cáo."));

        if (report.getStatus() != ReportStatus.OPEN) {
            throw new ApiException(HttpStatus.CONFLICT, "REPORT_ALREADY_RESOLVED", "Báo cáo đã được xử lý.");
        }

        report.resolve(adminId, note.strip(), clock.instant());

        notifications.notify(
            report.getReporterAccountId(),
            NotificationType.SYSTEM,
            "Báo cáo đã được xử lý",
            "\"%s\": %s".formatted(report.getTitle(), report.getResolutionNote()),
            "/me/reports",
            report.getBookingId()
        );

        return toResponses(List.of(report), true).getFirst();
    }

    /** Thành viên của đơn, hoặc chủ của địa điểm có đơn. */
    private boolean isParticipant(UUID accountId, Booking booking) {
        if (accountId.equals(booking.getMemberAccountId())) {
            return true;
        }
        return venues.findById(booking.getCourt().getVenueId())
            .map(venue -> accountId.equals(venue.getOwnerAccountId()))
            .orElse(false);
    }

    private PageResponse<ReportResponse> toPage(Page<Report> page, boolean includeReporter) {
        List<ReportResponse> items = toResponses(page.getContent(), includeReporter);
        return new PageResponse<>(items, page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }

    /** Đọc theo lô đơn, tệp và người gửi để không truy vấn từng báo cáo. */
    private List<ReportResponse> toResponses(List<Report> content, boolean includeReporter) {
        if (content.isEmpty()) {
            return List.of();
        }

        Set<UUID> bookingIds = content.stream().map(Report::getBookingId)
            .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<UUID, String> bookingCodes = bookingIds.isEmpty() ? Map.of()
            : bookings.findAllById(bookingIds).stream()
                .collect(Collectors.toMap(Booking::getId, Booking::getBookingCode));

        List<UUID> fileIds = content.stream().flatMap(r -> r.getAttachmentFileIds().stream()).distinct().toList();
        Map<UUID, StoredFile> fileMap = fileIds.isEmpty() ? Map.of()
            : uploads.findAll(fileIds).stream().collect(Collectors.toMap(StoredFile::getId, Function.identity()));

        Map<UUID, User> reporters = !includeReporter ? Map.of()
            : users.findAllById(content.stream().map(Report::getReporterAccountId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(User::getId, Function.identity()));

        return content.stream().map(report -> new ReportResponse(
            report.getId(),
            report.getTitle(),
            report.getDescription(),
            report.getBookingId() == null ? null : bookingCodes.get(report.getBookingId()),
            report.getAttachmentFileIds().stream()
                .map(fileMap::get)
                .filter(Objects::nonNull)
                // Người xem là người gửi hoặc quản trị viên: được nhận đường dẫn kèm khóa của tệp riêng tư.
                .map(file -> new ReportResponse.Attachment(file.getOriginalName(), file.getStorageKey()))
                .toList(),
            report.getStatus(),
            report.getCreatedAt(),
            report.getResolvedAt() == null ? null
                : new ReportResponse.Resolution(report.getResolutionNote(), report.getResolvedAt()),
            includeReporter ? reporterOf(reporters.get(report.getReporterAccountId())) : null
        )).toList();
    }

    private static ReportResponse.Reporter reporterOf(User user) {
        if (user == null) {
            return new ReportResponse.Reporter("", "");
        }
        return new ReportResponse.Reporter(
            user.getFullName(),
            user.getAccountCode() == null ? "" : user.getAccountCode()
        );
    }
}
