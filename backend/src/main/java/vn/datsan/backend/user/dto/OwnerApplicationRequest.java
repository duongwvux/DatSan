package vn.datsan.backend.user.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import vn.datsan.backend.user.entity.OwnerDocumentType;

/**
 * POST /owner-applications (UC-04, use-case-api.md mục 7.2). Độ dài khớp form ở frontend
 * (features/owner-application). Số điện thoại, độ tuổi, loại sân và giấy tờ do service kiểm tra.
 */
public record OwnerApplicationRequest(
    // Cá nhân
    @NotNull LocalDate dateOfBirth,
    @NotBlank @Pattern(regexp = "\\d{12}", message = "Số CCCD gồm 12 chữ số") String nationalId,
    @NotNull @PastOrPresent LocalDate nationalIdIssueDate,
    @NotBlank @Size(max = 255) String permanentAddress,
    @NotBlank @Size(max = 30) String phone,

    // Hộ kinh doanh
    @NotBlank @Size(max = 255) String businessName,
    @NotBlank @Size(max = 255) String registeredAddress,
    @NotBlank @Size(max = 255) String businessSector,
    @NotNull @Positive @Digits(integer = 16, fraction = 2) BigDecimal businessCapital,
    @NotNull @Positive @Max(100_000) Integer employeeCount,
    @NotBlank @Size(max = 255) String establishmentSubject,

    // Địa điểm dự kiến
    @NotBlank @Size(max = 255) String proposedVenueName,
    @NotBlank @Size(max = 255) String proposedVenueAddress,
    @NotEmpty @Size(max = 20) List<@NotNull UUID> sportIds,
    @NotNull @Positive @Digits(integer = 10, fraction = 2) BigDecimal proposedAreaM2,
    @NotNull @Positive @Max(1_000) Integer proposedCourtCount,
    @NotBlank @Size(max = 255) String openingHours,
    @Size(max = 2000) String facilityDescription,

    // Nhận tiền
    @NotBlank @Size(max = 150) String bankName,
    @NotBlank @Pattern(regexp = "\\d{6,20}", message = "Số tài khoản gồm 6–20 chữ số") String bankAccountNumber,
    @NotBlank @Size(max = 180) String bankAccountHolder,

    // Giấy tờ: mỗi loại một tệp đã tải lên với mục đích OWNER_DOCUMENT
    @NotNull @Size(max = 10) List<@Valid @NotNull Document> documents
) {
    public record Document(
        @NotNull OwnerDocumentType type,
        @NotNull UUID uploadId
    ) {
    }
}
