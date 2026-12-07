package vn.datsan.backend.payment.dto;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Dữ liệu SePay gửi tới webhook khi tài khoản có giao dịch. Bỏ qua trường lạ để SePay thêm trường
 * mới không làm hỏng webhook.
 *
 * @param id              mã giao dịch phía SePay, dùng chống ghi nhận trùng
 * @param transactionDate giờ giao dịch phía ngân hàng, dạng {@code yyyy-MM-dd HH:mm:ss} giờ Việt Nam
 * @param code            mã thanh toán SePay tự tách theo cấu hình, có thể null
 * @param transferType    {@code in} là tiền vào, {@code out} là tiền ra
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SepayWebhookPayload(
        Long id,
        String gateway,
        String transactionDate,
        String accountNumber,
        String subAccount,
        String code,
        String content,
        String transferType,
        BigDecimal transferAmount,
        String referenceCode,
        String description
) {
}
