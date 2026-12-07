package vn.datsan.backend.payment.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Cấu hình thanh toán, tiền tố {@code datsan.payment}.
 *
 * @param sepay          webhook SePay
 * @param defaultPayout  tài khoản nhận tiền dùng chung khi địa điểm chưa khai báo tài khoản riêng
 *                       (Q16: môi trường demo dùng một tài khoản SePay cho mọi địa điểm)
 * @param vietqr         cách dựng ảnh mã VietQR
 * @param matchLookback  khoảng thời gian tìm yêu cầu thanh toán gần đây khi nội dung chuyển khoản
 *                       bị ngân hàng ghép dính chữ, không tách được mã đơn
 */
@ConfigurationProperties("datsan.payment")
public record PaymentProperties(
    @DefaultValue Sepay sepay,
    @DefaultValue Payout defaultPayout,
    @DefaultValue VietQr vietqr,
    @DefaultValue("7d") Duration matchLookback
) {

    /**
     * @param apiKey API key cấu hình ở mục Webhooks của SePay (kiểu chứng thực "API Key");
     *               SePay gửi lại trong header {@code Authorization: Apikey <key>}.
     *               Để trống thì webhook từ chối mọi request.
     */
    public record Sepay(
        @DefaultValue("") String apiKey
    ) {
    }

    /**
     * @param bankBin mã BIN ngân hàng theo danh sách VietQR, ví dụ 970422 là MB Bank
     */
    public record Payout(
        @DefaultValue("") String bankBin,
        @DefaultValue("") String bankName,
        @DefaultValue("") String accountNumber,
        @DefaultValue("") String accountHolder
    ) {

        public boolean isConfigured() {
            return !bankBin.isBlank() && !accountNumber.isBlank() && !accountHolder.isBlank();
        }
    }

    /**
     * @param imageBaseUrl dịch vụ dựng ảnh VietQR (img.vietqr.io, miễn phí, không cần khóa)
     * @param template     mẫu ảnh: compact, compact2, qr_only, print
     */
    public record VietQr(
        @DefaultValue("https://img.vietqr.io/image") String imageBaseUrl,
        @DefaultValue("compact2") String template
    ) {
    }
}
