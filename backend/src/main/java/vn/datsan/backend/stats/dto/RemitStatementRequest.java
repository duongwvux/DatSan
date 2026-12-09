package vn.datsan.backend.stats.dto;

import java.time.Instant;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record RemitStatementRequest(
        @Positive(message = "Số tiền nộp phải lớn hơn 0.")
        long amount,
        @NotNull(message = "Thiếu thời điểm chuyển khoản.")
        Instant remittedAt,
        @NotBlank(message = "Vui lòng nhập mã giao dịch chuyển khoản.")
        @Size(max = 150, message = "Mã giao dịch tối đa 150 ký tự.")
        String transferReference,
        UUID proofFileId
) {
}
