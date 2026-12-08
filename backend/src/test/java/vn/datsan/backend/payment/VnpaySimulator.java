package vn.datsan.backend.payment;

import static java.nio.charset.StandardCharsets.US_ASCII;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.net.URLEncoder;
import java.util.HexFormat;
import java.util.Map;
import java.util.StringJoiner;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicLong;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Đóng vai VNPAY sandbox trong test: dựng dữ liệu kết quả thanh toán gửi về IPN/Return URL và ký
 * bằng hash secret của cấu hình test, theo đúng cách VNPAY ký (viết riêng, không dùng code của backend).
 */
final class VnpaySimulator {
    static final String TMN_CODE = "TESTTMN1";
    static final String HASH_SECRET = "TESTHASHSECRETTESTHASHSECRET1234";
    static final String IPN = "/api/v1/payments/vnpay/ipn";
    static final String RETURN = "/api/v1/payments/vnpay/return";

    private static final AtomicLong TRANSACTION_NO = new AtomicLong(14_000_000L + System.currentTimeMillis() % 1_000_000);

    private VnpaySimulator() {
    }

    /** Kết quả của mã giao dịch {@code txnRef}: {@code 00} thành công, {@code 24} khách hủy… */
    static Map<String, String> result(String txnRef, long amount, String responseCode) {
        boolean success = "00".equals(responseCode);
        Map<String, String> params = new TreeMap<>();
        params.put("vnp_Amount", String.valueOf(amount * 100));
        params.put("vnp_BankCode", "NCB");
        params.put("vnp_BankTranNo", success ? "VNP" + TRANSACTION_NO.get() : "");
        params.put("vnp_CardType", "ATM");
        params.put("vnp_OrderInfo", "Thanh toan don dat san");
        params.put("vnp_PayDate", "20261206100130");
        params.put("vnp_ResponseCode", responseCode);
        params.put("vnp_TmnCode", TMN_CODE);
        params.put("vnp_TransactionNo", success ? String.valueOf(TRANSACTION_NO.incrementAndGet()) : "0");
        params.put("vnp_TransactionStatus", success ? "00" : "02");
        params.put("vnp_TxnRef", txnRef);
        return params;
    }

    /** Thêm chữ ký như VNPAY; sửa {@code params} sau bước này thì chữ ký không còn đúng. */
    static Map<String, String> signed(Map<String, String> params) {
        Map<String, String> result = new TreeMap<>(params);
        result.put("vnp_SecureHashType", "HmacSHA512");
        result.put("vnp_SecureHash", hmacSha512(canonical(params)));
        return result;
    }

    static MockHttpServletRequestBuilder call(String path, Map<String, String> params) {
        MockHttpServletRequestBuilder request = get(path);
        params.forEach(request::param);
        return request;
    }

    private static String canonical(Map<String, String> params) {
        StringJoiner joined = new StringJoiner("&");
        new TreeMap<>(params).forEach((key, value) -> {
            if (value != null && !value.isEmpty()) {
                joined.add(key + "=" + URLEncoder.encode(value, US_ASCII));
            }
        });
        return joined.toString();
    }

    private static String hmacSha512(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA512");
            mac.init(new SecretKeySpec(HASH_SECRET.getBytes(UTF_8), "HmacSHA512"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
