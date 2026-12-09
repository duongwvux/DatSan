package vn.datsan.backend.admin.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.admin.dto.AdminOwnerApplicationResponse;
import vn.datsan.backend.admin.dto.OwnerApplicationDecisionRequest;
import vn.datsan.backend.admin.entity.OwnerApplication;
import vn.datsan.backend.admin.entity.OwnerApplicationDocument;
import vn.datsan.backend.admin.entity.OwnerApplicationStatus;
import vn.datsan.backend.admin.repository.OwnerApplicationDocumentRepository;
import vn.datsan.backend.admin.repository.OwnerApplicationRepository;
import vn.datsan.backend.common.exception.ApiException;
import vn.datsan.backend.common.exception.BusinessValidationException;
import vn.datsan.backend.common.exception.FieldErrorResponse;
import vn.datsan.backend.common.exception.ResourceNotFoundException;
import vn.datsan.backend.common.web.PageResponse;
import vn.datsan.backend.notification.entity.NotificationType;
import vn.datsan.backend.notification.service.NotificationService;
import vn.datsan.backend.user.entity.Role;
import vn.datsan.backend.user.entity.StoredFile;
import vn.datsan.backend.user.entity.User;
import vn.datsan.backend.user.repository.StoredFileRepository;
import vn.datsan.backend.user.repository.UserRepository;
import vn.datsan.backend.user.service.UserAccountService;
import vn.datsan.backend.venue.entity.Sport;
import vn.datsan.backend.venue.repository.SportRepository;
import vn.datsan.backend.venue.repository.VenueRepository;
import vn.datsan.backend.venue.service.OwnerVenueService;

/** UC-17: Quản trị viên xem và duyệt hồ sơ xin làm chủ sân. */
@Service
@RequiredArgsConstructor
public class AdminOwnerApplicationService {
    private final OwnerApplicationRepository applications;
    private final OwnerApplicationDocumentRepository documents;
    private final UserRepository users;
    private final UserAccountService userAccounts;
    private final StoredFileRepository files;
    private final SportRepository sports;
    private final VenueRepository venues;
    private final OwnerVenueService ownerVenues;
    private final NotificationService notifications;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PageResponse<AdminOwnerApplicationResponse> list(
            OwnerApplicationStatus status,
            Pageable pageable
    ) {
        Page<OwnerApplication> page = status == null
                ? applications.findAllByOrderBySubmittedAtDesc(pageable)
                : applications.findByStatusOrderBySubmittedAtDesc(status, pageable);

        List<OwnerApplication> content = page.getContent();
        if (content.isEmpty()) {
            return PageResponse.of(page, app -> null);
        }

        Set<UUID> applicantIds = content.stream().map(OwnerApplication::getApplicantAccountId).collect(Collectors.toSet());
        Map<UUID, User> applicantMap = users.findAllById(applicantIds).stream()
                .collect(Collectors.toMap(User::getId, u -> u));

        Set<UUID> sportIds = content.stream().flatMap(a -> a.getSportIds().stream()).collect(Collectors.toSet());
        Map<UUID, String> sportNames = sportIds.isEmpty()
                ? Map.of()
                : sports.findAllById(sportIds).stream().collect(Collectors.toMap(Sport::getId, Sport::getName));

        List<UUID> appIds = content.stream().map(OwnerApplication::getId).toList();
        List<OwnerApplicationDocument> allDocs = documents.findByApplicationIdInOrderByUploadedAtAsc(appIds);
        Map<UUID, List<OwnerApplicationDocument>> docsByApp = allDocs.stream()
                .collect(Collectors.groupingBy(OwnerApplicationDocument::getApplicationId));

        Set<UUID> fileIds = allDocs.stream().map(OwnerApplicationDocument::getFileId).collect(Collectors.toSet());
        Map<UUID, StoredFile> fileMap = fileIds.isEmpty()
                ? Map.of()
                : files.findAllById(fileIds).stream().collect(Collectors.toMap(StoredFile::getId, f -> f));

        return PageResponse.of(page, app -> toResponse(
                app,
                applicantMap.get(app.getApplicantAccountId()),
                sportNames,
                docsByApp.getOrDefault(app.getId(), List.of()),
                fileMap
        ));
    }

    @Transactional(readOnly = true)
    public AdminOwnerApplicationResponse get(UUID applicationId) {
        OwnerApplication app = applications.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ chủ sân."));

        User applicant = users.findById(app.getApplicantAccountId()).orElse(null);
        Map<UUID, String> sportNames = app.getSportIds().isEmpty()
                ? Map.of()
                : sports.findAllById(app.getSportIds()).stream()
                        .collect(Collectors.toMap(Sport::getId, Sport::getName));
        List<OwnerApplicationDocument> appDocs = documents.findByApplicationIdOrderByUploadedAtAsc(app.getId());
        Set<UUID> fileIds = appDocs.stream().map(OwnerApplicationDocument::getFileId).collect(Collectors.toSet());
        Map<UUID, StoredFile> fileMap = fileIds.isEmpty()
                ? Map.of()
                : files.findAllById(fileIds).stream().collect(Collectors.toMap(StoredFile::getId, f -> f));

        return toResponse(app, applicant, sportNames, appDocs, fileMap);
    }

    @Transactional
    public AdminOwnerApplicationResponse decide(
            UUID adminId,
            UUID applicationId,
            OwnerApplicationDecisionRequest request
    ) {
        OwnerApplication app = applications.findForUpdateById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ chủ sân."));

        if (app.getStatus() != OwnerApplicationStatus.PENDING) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "OWNER_APPLICATION_ALREADY_DECIDED",
                    "Hồ sơ đã được xử lý."
            );
        }

        Instant now = clock.instant();
        if (request.decision() == OwnerApplicationDecisionRequest.Decision.REJECTED) {
            if (request.reason() == null || request.reason().isBlank()) {
                throw new BusinessValidationException(List.of(
                        new FieldErrorResponse("reason", "REQUIRED", "Vui lòng nhập lý do từ chối.")
                ));
            }
            app.reject(adminId, request.reason().trim(), now);
            notifications.notify(
                    app.getApplicantAccountId(),
                    NotificationType.OWNER_APPLICATION_DECIDED,
                    "Hồ sơ chủ sân bị từ chối",
                    "Lý do: " + app.getRejectionReason(),
                    "/me/owner-application",
                    null
            );
            return get(app.getId());
        }

        if (venues.existsByOwnerAccountId(app.getApplicantAccountId())) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "OWNER_VENUE_LIMIT",
                    "Mỗi chủ sân chỉ quản lý tối đa một địa điểm."
            );
        }

        userAccounts.grantRole(app.getApplicantAccountId(), Role.OWNER);
        ownerVenues.createFromApprovedApplication(
                app.getApplicantAccountId(),
                app.getId(),
                app.getProposedVenueName(),
                app.getProposedVenueAddress(),
                app.getPhone(),
                app.getProposedAreaM2(),
                app.getFacilityDescription(),
                app.getBankBin(),
                app.getBankName(),
                app.getBankAccountHolder(),
                app.getBankAccountNumber()
        );
        app.approve(adminId, now);

        notifications.notify(
                app.getApplicantAccountId(),
                NotificationType.OWNER_APPLICATION_DECIDED,
                "Hồ sơ chủ sân đã được duyệt",
                "Bạn đã có thể quản lý địa điểm của mình.",
                "/owner",
                null
        );

        return get(app.getId());
    }

    private static AdminOwnerApplicationResponse toResponse(
            OwnerApplication app,
            User applicant,
            Map<UUID, String> sportNames,
            List<OwnerApplicationDocument> docs,
            Map<UUID, StoredFile> fileMap
    ) {
        AdminOwnerApplicationResponse.ApplicantSummary applicantSummary = new AdminOwnerApplicationResponse.ApplicantSummary(
                app.getApplicantAccountId(),
                applicant != null ? applicant.getFullName() : "",
                applicant != null ? applicant.getEmail() : "",
                applicant != null && applicant.getAccountCode() != null ? applicant.getAccountCode() : ""
        );

        List<String> appSportNames = app.getSportIds().stream()
                .map(id -> sportNames.getOrDefault(id, ""))
                .filter(s -> !s.isEmpty())
                .toList();

        AdminOwnerApplicationResponse.Detail detail = new AdminOwnerApplicationResponse.Detail(
                app.getDateOfBirth(),
                app.getNationalId(),
                app.getNationalIdIssueDate(),
                app.getPermanentAddress(),
                app.getPhone(),
                app.getBusinessName(),
                app.getRegisteredAddress(),
                app.getBusinessSector(),
                app.getBusinessCapital(),
                app.getEmployeeCount(),
                app.getEstablishmentSubject(),
                app.getProposedVenueName(),
                app.getProposedVenueAddress(),
                appSportNames,
                app.getProposedAreaM2(),
                app.getProposedCourtCount(),
                app.getOpeningHours(),
                app.getFacilityDescription(),
                app.getBankName(),
                app.getBankAccountNumber(),
                app.getBankAccountHolder()
        );

        List<AdminOwnerApplicationResponse.DocumentItem> docItems = docs.stream()
                .map(doc -> {
                    StoredFile file = fileMap.get(doc.getFileId());
                    String fileName = file != null ? file.getOriginalName() : "giay-to.pdf";
                    String url = file != null ? file.getStorageKey() : "/api/v1/uploads/" + doc.getFileId();
                    return new AdminOwnerApplicationResponse.DocumentItem(doc.getDocumentType(), fileName, url);
                })
                .toList();

        return new AdminOwnerApplicationResponse(
                app.getId(),
                app.getStatus(),
                app.getProposedVenueName(),
                app.getProposedVenueAddress(),
                app.getBusinessName(),
                app.getSubmittedAt(),
                app.getReviewedAt(),
                app.getRejectionReason(),
                applicantSummary,
                detail,
                docItems
        );
    }
}
