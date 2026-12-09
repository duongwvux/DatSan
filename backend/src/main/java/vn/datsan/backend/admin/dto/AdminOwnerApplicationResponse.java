package vn.datsan.backend.admin.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import vn.datsan.backend.admin.entity.OwnerApplicationStatus;

public record AdminOwnerApplicationResponse(
        UUID id,
        OwnerApplicationStatus status,
        String proposedVenueName,
        String proposedVenueAddress,
        String businessName,
        Instant submittedAt,
        Instant decidedAt,
        String rejectionReason,
        ApplicantSummary applicant,
        Detail detail,
        List<DocumentItem> documents
) {
    public record ApplicantSummary(
            UUID id,
            String fullName,
            String email,
            String accountCode
    ) {
    }

    public record Detail(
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
            List<String> sportNames,
            BigDecimal proposedAreaM2,
            int proposedCourtCount,
            String openingHours,
            String facilityDescription,
            String bankName,
            String bankAccountNumber,
            String bankAccountHolder
    ) {
    }

    public record DocumentItem(
            String type,
            String fileName,
            String url
    ) {
    }
}
