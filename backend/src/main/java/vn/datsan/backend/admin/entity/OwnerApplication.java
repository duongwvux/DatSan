package vn.datsan.backend.admin.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "owner_applications")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OwnerApplication {

    @Id
    private UUID id;

    @Column(name = "applicant_account_id", nullable = false)
    private UUID applicantAccountId;

    @Column(name = "date_of_birth", nullable = false)
    private LocalDate dateOfBirth;

    @Column(name = "national_id", nullable = false, length = 40)
    private String nationalId;

    @Column(name = "national_id_issue_date", nullable = false)
    private LocalDate nationalIdIssueDate;

    @Column(name = "permanent_address", nullable = false, columnDefinition = "text")
    private String permanentAddress;

    @Column(nullable = false, length = 25)
    private String phone;

    @Column(name = "business_name", nullable = false, length = 255)
    private String businessName;

    @Column(name = "registered_address", nullable = false, columnDefinition = "text")
    private String registeredAddress;

    @Column(name = "business_sector", nullable = false, length = 255)
    private String businessSector;

    @Column(name = "business_capital", nullable = false, precision = 18, scale = 2)
    private BigDecimal businessCapital;

    @Column(name = "employee_count", nullable = false)
    private int employeeCount;

    @Column(name = "establishment_subject", nullable = false, length = 255)
    private String establishmentSubject;

    @Column(name = "proposed_venue_name", nullable = false, length = 255)
    private String proposedVenueName;

    @Column(name = "proposed_venue_address", nullable = false, columnDefinition = "text")
    private String proposedVenueAddress;

    @Column(name = "proposed_area_m2", nullable = false, precision = 12, scale = 2)
    private BigDecimal proposedAreaM2;

    @Column(name = "proposed_court_count", nullable = false)
    private int proposedCourtCount;

    @Column(name = "opening_hours", nullable = false, length = 255)
    private String openingHours;

    @Column(name = "facility_description", columnDefinition = "text")
    private String facilityDescription;

    @Column(name = "bank_bin", nullable = false, length = 10)
    private String bankBin;

    @Column(name = "bank_name", nullable = false, length = 150)
    private String bankName;

    @Column(name = "bank_account_number", nullable = false, length = 40)
    private String bankAccountNumber;

    @Column(name = "bank_account_holder", nullable = false, length = 180)
    private String bankAccountHolder;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "owner_application_sports", joinColumns = @JoinColumn(name = "application_id"))
    @Column(name = "sport_id", nullable = false)
    private Set<UUID> sportIds = new LinkedHashSet<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OwnerApplicationStatus status;

    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;

    @Column(name = "reviewed_by_account_id")
    private UUID reviewedByAccountId;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "rejection_reason", columnDefinition = "text")
    private String rejectionReason;

    /** Hồ sơ mới ở trạng thái PENDING (UC-04, TV5 gọi khi thành viên nộp hồ sơ). */
    public static OwnerApplication submit(UUID applicantAccountId, Submission data, Instant now) {
        OwnerApplication app = new OwnerApplication();
        app.id = UUID.randomUUID();
        app.applicantAccountId = Objects.requireNonNull(applicantAccountId);
        app.dateOfBirth = data.dateOfBirth();
        app.nationalId = data.nationalId();
        app.nationalIdIssueDate = data.nationalIdIssueDate();
        app.permanentAddress = data.permanentAddress();
        app.phone = data.phone();
        app.businessName = data.businessName();
        app.registeredAddress = data.registeredAddress();
        app.businessSector = data.businessSector();
        app.businessCapital = data.businessCapital();
        app.employeeCount = data.employeeCount();
        app.establishmentSubject = data.establishmentSubject();
        app.proposedVenueName = data.proposedVenueName();
        app.proposedVenueAddress = data.proposedVenueAddress();
        app.proposedAreaM2 = data.proposedAreaM2();
        app.proposedCourtCount = data.proposedCourtCount();
        app.openingHours = data.openingHours();
        app.facilityDescription = data.facilityDescription();
        app.bankBin = data.bankBin();
        app.bankName = data.bankName();
        app.bankAccountNumber = data.bankAccountNumber();
        app.bankAccountHolder = data.bankAccountHolder();
        app.sportIds.addAll(data.sportIds());
        app.status = OwnerApplicationStatus.PENDING;
        app.submittedAt = Objects.requireNonNull(now);
        return app;
    }

    /** Dữ liệu hồ sơ đã kiểm tra và chuẩn hóa ở tầng gọi. */
    public record Submission(
            LocalDate dateOfBirth,
            String nationalId,
            LocalDate nationalIdIssueDate,
            String permanentAddress,
            String phone,
            String businessName,
            String registeredAddress,
            String businessSector,
            BigDecimal businessCapital,
            int employeeCount,
            String establishmentSubject,
            String proposedVenueName,
            String proposedVenueAddress,
            Set<UUID> sportIds,
            BigDecimal proposedAreaM2,
            int proposedCourtCount,
            String openingHours,
            String facilityDescription,
            String bankBin,
            String bankName,
            String bankAccountNumber,
            String bankAccountHolder
    ) {
    }

    public void approve(UUID adminId, Instant now) {
        this.status = OwnerApplicationStatus.APPROVED;
        this.reviewedByAccountId = Objects.requireNonNull(adminId);
        this.reviewedAt = Objects.requireNonNull(now);
        this.rejectionReason = null;
    }

    public void reject(UUID adminId, String reason, Instant now) {
        this.status = OwnerApplicationStatus.REJECTED;
        this.reviewedByAccountId = Objects.requireNonNull(adminId);
        this.reviewedAt = Objects.requireNonNull(now);
        this.rejectionReason = Objects.requireNonNull(reason);
    }
}
