package vn.datsan.backend.user.service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.admin.entity.OwnerApplication;
import vn.datsan.backend.admin.entity.OwnerApplicationDocument;
import vn.datsan.backend.admin.entity.OwnerApplicationStatus;
import vn.datsan.backend.admin.repository.OwnerApplicationDocumentRepository;
import vn.datsan.backend.admin.repository.OwnerApplicationRepository;
import vn.datsan.backend.common.exception.ApiException;
import vn.datsan.backend.common.exception.BusinessValidationException;
import vn.datsan.backend.common.exception.FieldErrorResponse;
import vn.datsan.backend.common.exception.ResourceNotFoundException;
import vn.datsan.backend.notification.entity.NotificationType;
import vn.datsan.backend.notification.service.NotificationService;
import vn.datsan.backend.user.dto.OwnerApplicationRequest;
import vn.datsan.backend.user.entity.FilePurpose;
import vn.datsan.backend.user.entity.OwnerDocumentType;
import vn.datsan.backend.user.entity.Role;
import vn.datsan.backend.user.entity.User;
import vn.datsan.backend.user.repository.UserRepository;
import vn.datsan.backend.venue.repository.SportRepository;
import vn.datsan.backend.venue.repository.VenueRepository;

/**
 * UC-04: thành viên nộp hồ sơ xin làm chủ sân. Quản trị viên duyệt ở
 * {@code AdminOwnerApplicationService} (TV4, UC-17).
 */
@Service
@RequiredArgsConstructor
public class OwnerApplicationService {
    /**
     * Form không thu mã BIN ngân hàng; dùng giá trị mặc định của cột (V11). Theo Q16, demo
     * thanh toán qua một terminal VNPAY chung nên tài khoản nhận tiền chưa dùng để chuyển tiền.
     */
    static final String DEFAULT_BANK_BIN = "970422";

    private final OwnerApplicationRepository applications;
    private final OwnerApplicationDocumentRepository documents;
    private final UserRepository users;
    private final UploadService uploads;
    private final SportRepository sports;
    private final VenueRepository venues;
    private final NotificationService notifications;
    private final Clock clock;

    @Transactional
    public OwnerApplication submit(UUID applicantId, OwnerApplicationRequest request) {
        // Khóa dòng tài khoản: hai lần nộp đồng thời không cùng vượt qua kiểm tra Q15.
        User applicant = users.findForUpdateById(applicantId)
            .orElseThrow(() -> new ApiException(
                HttpStatus.UNAUTHORIZED, "INVALID_TOKEN", "Phiên đăng nhập không hợp lệ."
            ));

        if (applicant.getRoles().contains(Role.OWNER) || venues.existsByOwnerAccountId(applicantId)) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "ALREADY_OWNER",
                "Tài khoản đã là chủ sân."
            );
        }

        if (applications.existsByApplicantAccountIdAndStatus(applicantId, OwnerApplicationStatus.PENDING)) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "OWNER_APPLICATION_PENDING",
                "Bạn đang có hồ sơ chờ duyệt."
            );
        }

        List<FieldErrorResponse> errors = new ArrayList<>();

        if (!DateOfBirthPolicy.isValid(request.dateOfBirth(), clock)) {
            errors.add(new FieldErrorResponse(
                "dateOfBirth",
                "INVALID_DATE",
                "Ngày sinh không hợp lệ (phải đủ %d tuổi).".formatted(DateOfBirthPolicy.MIN_AGE_YEARS)
            ));
        } else if (request.nationalIdIssueDate().isBefore(request.dateOfBirth())) {
            errors.add(new FieldErrorResponse(
                "nationalIdIssueDate", "INVALID_DATE", "Ngày cấp phải sau ngày sinh."
            ));
        }

        Optional<String> phone = PhoneNormalizer.normalize(request.phone());
        if (phone.isEmpty()) {
            errors.add(new FieldErrorResponse("phone", "INVALID_FORMAT", "Số điện thoại không hợp lệ."));
        }

        Set<UUID> sportIds = new LinkedHashSet<>(request.sportIds());
        if (sports.findAllById(sportIds).size() != sportIds.size()) {
            errors.add(new FieldErrorResponse("sportIds", "RESOURCE_NOT_FOUND", "Loại hình sân không tồn tại."));
        }

        validateDocumentTypes(request.documents(), errors);

        if (!errors.isEmpty()) {
            throw new BusinessValidationException(errors);
        }

        // Mỗi giấy tờ phải là tệp của chính người nộp, tải lên với mục đích OWNER_DOCUMENT.
        for (int i = 0; i < request.documents().size(); i++) {
            uploads.requireOwnUpload(
                applicantId,
                request.documents().get(i).uploadId(),
                FilePurpose.OWNER_DOCUMENT,
                "documents[%d].uploadId".formatted(i)
            );
        }

        Instant now = clock.instant();
        OwnerApplication application = applications.save(OwnerApplication.submit(
            applicantId,
            new OwnerApplication.Submission(
                request.dateOfBirth(),
                request.nationalId().strip(),
                request.nationalIdIssueDate(),
                request.permanentAddress().strip(),
                phone.orElseThrow(),
                request.businessName().strip(),
                request.registeredAddress().strip(),
                request.businessSector().strip(),
                request.businessCapital(),
                request.employeeCount(),
                request.establishmentSubject().strip(),
                request.proposedVenueName().strip(),
                request.proposedVenueAddress().strip(),
                sportIds,
                request.proposedAreaM2(),
                request.proposedCourtCount(),
                request.openingHours().strip(),
                blankToNull(request.facilityDescription()),
                DEFAULT_BANK_BIN,
                request.bankName().strip(),
                request.bankAccountNumber().strip(),
                request.bankAccountHolder().strip()
            ),
            now
        ));

        request.documents().forEach(document -> documents.save(new OwnerApplicationDocument(
            application.getId(),
            document.uploadId(),
            document.type().name(),
            now
        )));

        notifications.notifyAdmins(
            NotificationType.SYSTEM,
            "Hồ sơ chủ sân mới",
            "%s gửi hồ sơ cho \"%s\".".formatted(applicant.getFullName(), application.getProposedVenueName()),
            "/admin/owner-applications",
            null
        );

        return application;
    }

    /** Hồ sơ gần nhất của chính mình; 404 nếu chưa nộp lần nào. */
    @Transactional(readOnly = true)
    public OwnerApplication latest(UUID applicantId) {
        return applications.findFirstByApplicantAccountIdOrderBySubmittedAtDesc(applicantId)
            .orElseThrow(() -> new ResourceNotFoundException("Bạn chưa nộp hồ sơ chủ sân."));
    }

    /** Đủ bốn loại giấy tờ, mỗi loại một tệp, không dùng một tệp cho hai loại. */
    private static void validateDocumentTypes(
            List<OwnerApplicationRequest.Document> submitted,
            List<FieldErrorResponse> errors
    ) {
        Set<OwnerDocumentType> types = EnumSet.noneOf(OwnerDocumentType.class);
        Set<UUID> uploadIds = new HashSet<>();
        boolean duplicated = false;

        for (OwnerApplicationRequest.Document document : submitted) {
            boolean newType = types.add(document.type());
            boolean newUpload = uploadIds.add(document.uploadId());
            duplicated = duplicated || !newType || !newUpload;
        }

        if (duplicated || types.size() != OwnerDocumentType.values().length) {
            errors.add(new FieldErrorResponse(
                "documents",
                "INVALID_VALUE",
                "Cần đủ bốn loại giấy tờ, mỗi loại một tệp."
            ));
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
