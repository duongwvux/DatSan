package vn.datsan.backend.offer.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * POST /owner/discount-codes (UC-14). Mã 3–20 chữ hoặc số, không phân biệt hoa thường (lưu chữ hoa).
 * {@code validFrom}/{@code validTo} là ngày theo giờ Việt Nam, áp dụng hết ngày {@code validTo}.
 */
public record CreateDiscountCodeRequest(
    @NotNull @Pattern(regexp = "\\s*[A-Za-z0-9]{3,20}\\s*", message = "Mã gồm 3–20 chữ hoặc số.") String code,
    @NotEmpty @Size(max = 100) List<@NotNull UUID> courtIds,
    @NotNull LocalDate validFrom,
    @NotNull LocalDate validTo,
    @NotNull @Min(1) @Max(100) Integer percentOff
) {
}
