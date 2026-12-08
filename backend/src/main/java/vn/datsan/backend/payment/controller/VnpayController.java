package vn.datsan.backend.payment.controller;

import java.net.URI;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.payment.config.PaymentProperties;
import vn.datsan.backend.payment.service.VnpayResultService;

/**
 * Hai điểm VNPAY gọi về, không dùng JWT mà xác thực bằng chữ ký HMAC của VNPAY.
 *
 * <ul>
 *   <li>IPN: VNPAY gọi server-to-server, cần URL công khai (khai báo ở trang quản trị merchant VNPAY).
 *       Luôn trả HTTP 200 với {@code RspCode} theo quy định của VNPAY.</li>
 *   <li>Return URL: trình duyệt của người mua quay về sau khi thanh toán. Ghi nhận kết quả giống IPN
 *       (cùng dữ liệu đã ký, chỉ ghi một lần) để demo ở máy vẫn chạy khi IPN không gọi tới được,
 *       rồi chuyển về trang thanh toán của đơn.</li>
 * </ul>
 */
@RestController
@RequiredArgsConstructor
public class VnpayController {
    public static final String BASE_PATH = "/api/v1/payments/vnpay/";
    public static final String IPN_PATH = BASE_PATH + "ipn";
    public static final String RETURN_PATH = BASE_PATH + "return";

    private final VnpayResultService results;
    private final PaymentProperties properties;

    public record IpnResponse(@JsonProperty("RspCode") String rspCode, @JsonProperty("Message") String message) {
    }

    @GetMapping(IPN_PATH)
    public IpnResponse ipn(@RequestParam Map<String, String> params) {
        VnpayResultService.Result result = results.handle(params);
        return new IpnResponse(result.rspCode(), result.message());
    }

    @GetMapping(RETURN_PATH)
    public ResponseEntity<Void> returnFromGateway(@RequestParam Map<String, String> params) {
        VnpayResultService.Result result = results.handle(params);
        String base = properties.frontendBaseUrl().replaceAll("/+$", "");
        String path = result.bookingId() == null
            ? "/me/bookings"
            : "/me/bookings/" + result.bookingId() + "/payment";

        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(base + path)).build();
    }
}
