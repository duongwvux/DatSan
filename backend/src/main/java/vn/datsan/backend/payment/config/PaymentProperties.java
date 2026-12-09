package vn.datsan.backend.payment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Cấu hình thanh toán, tiền tố {@code datsan.payment}.
 *
 * @param vnpay           cổng thanh toán VNPAY
 * @param frontendBaseUrl origin của frontend; sau Return URL người dùng được chuyển về trang thanh toán ở đây
 */
@ConfigurationProperties("datsan.payment")
public record PaymentProperties(
    @DefaultValue Vnpay vnpay,
    @DefaultValue("http://localhost:5173") String frontendBaseUrl
) {

    /**
     * Thông tin terminal VNPAY. Bản sandbox đăng ký miễn phí ở https://sandbox.vnpayment.vn/devreg/
     * và nhận {@code vnp_TmnCode}, {@code vnp_HashSecret} qua email.
     *
     * @param tmnCode    mã website ({@code vnp_TmnCode})
     * @param hashSecret chuỗi bí mật ký HMAC-SHA512 ({@code vnp_HashSecret}); không được lộ ra frontend
     * @param payUrl     trang thanh toán của VNPAY (sandbox hoặc production)
     * @param returnUrl  VNPAY chuyển trình duyệt về đây sau khi thanh toán xong ({@code vnp_ReturnUrl})
     */
    public record Vnpay(
        @DefaultValue("") String tmnCode,
        @DefaultValue("") String hashSecret,
        @DefaultValue("https://sandbox.vnpaytest.vn/paymentv2/vpcpay.html") String payUrl,
        @DefaultValue("http://localhost:5173/api/v1/payments/vnpay/return") String returnUrl
    ) {

        public boolean isConfigured() {
            return !tmnCode.isBlank() && !hashSecret.isBlank();
        }
    }
}
