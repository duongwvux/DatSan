package vn.datsan.backend.payment.service;

import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.payment.config.PaymentProperties;

/**
 * Dựng link ảnh VietQR có sẵn số tiền và nội dung chuyển khoản. Ứng dụng ngân hàng quét mã sẽ
 * điền sẵn cả hai, thành viên không phải gõ tay mã đơn.
 */
@Component
@RequiredArgsConstructor
public class VietQrService {
    private final PaymentProperties properties;

    public String imageUrl(PayoutAccount account, long amount, String transferContent) {
        PaymentProperties.VietQr vietqr = properties.vietqr();

        return UriComponentsBuilder.fromUriString(vietqr.imageBaseUrl())
            .pathSegment(account.bankBin() + "-" + account.accountNumber() + "-" + vietqr.template() + ".png")
            .queryParam("amount", amount)
            .queryParam("addInfo", transferContent)
            .queryParam("accountName", account.accountHolder())
            .encode()
            .build()
            .toUriString();
    }
}
