package vn.datsan.backend.payment.service;

import static java.nio.charset.StandardCharsets.US_ASCII;
import static java.nio.charset.StandardCharsets.UTF_8;

import java.net.URLEncoder;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;
import java.util.TreeMap;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.notification.service.MessageFormats;
import vn.datsan.backend.payment.config.PaymentProperties;

/**
 * Ký và kiểm tra dữ liệu trao đổi với cổng VNPAY (API phiên bản 2.1.0). Cách ký theo tài liệu và code
 * mẫu của VNPAY: tham số sắp theo tên, bỏ giá trị rỗng, mã hóa URL kiểu US-ASCII (dấu cách thành "+"),
 * nối bằng "&", rồi ký HMAC-SHA512 bằng {@code vnp_HashSecret}. Chuỗi đem ký cũng chính là query string.
 */
@Component
@RequiredArgsConstructor
public class VnpayGateway {
    public static final String PROVIDER = "VNPAY";
    public static final String VERSION = "2.1.0";

    private static final String SECURE_HASH = "vnp_SecureHash";
    private static final String SECURE_HASH_TYPE = "vnp_SecureHashType";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final PaymentProperties properties;

    /**
     * @param amount    số tiền VND (VNPAY nhận đơn vị 1/100 đồng, đã nhân 100 khi ký)
     * @param orderInfo nội dung thanh toán: tiếng Việt không dấu, không ký tự đặc biệt
     * @param expiresAt quá mốc này VNPAY không cho thanh toán ({@code vnp_ExpireDate})
     */
    public record PayRequest(
            String txnRef,
            long amount,
            String orderInfo,
            String clientIp,
            Instant createdAt,
            Instant expiresAt
    ) {
    }

    /** Link chuyển người dùng sang trang thanh toán của VNPAY, đã ký. */
    public String payUrl(PayRequest request) {
        PaymentProperties.Vnpay vnpay = properties.vnpay();
        Map<String, String> params = new TreeMap<>();
        params.put("vnp_Version", VERSION);
        params.put("vnp_Command", "pay");
        params.put("vnp_TmnCode", vnpay.tmnCode());
        params.put("vnp_Amount", String.valueOf(Math.multiplyExact(request.amount(), 100L)));
        params.put("vnp_CurrCode", "VND");
        params.put("vnp_TxnRef", request.txnRef());
        params.put("vnp_OrderInfo", request.orderInfo());
        params.put("vnp_OrderType", "other");
        params.put("vnp_Locale", "vn");
        params.put("vnp_ReturnUrl", vnpay.returnUrl());
        params.put("vnp_IpAddr", request.clientIp());
        params.put("vnp_CreateDate", format(request.createdAt()));
        params.put("vnp_ExpireDate", format(request.expiresAt()));

        String query = canonical(params);
        return vnpay.payUrl() + "?" + query + "&" + SECURE_HASH + "=" + hmacSha512(vnpay.hashSecret(), query);
    }

    /**
     * Dữ liệu VNPAY gửi về (IPN, Return URL) có đúng chữ ký và đúng terminal của mình không.
     * Chỉ các tham số {@code vnp_*} được ký; so sánh thời gian hằng.
     */
    public boolean verify(Map<String, String> params) {
        PaymentProperties.Vnpay vnpay = properties.vnpay();
        String given = params.get(SECURE_HASH);

        if (!vnpay.isConfigured() || given == null || given.isBlank()
                || !vnpay.tmnCode().equals(params.get("vnp_TmnCode"))) {
            return false;
        }

        Map<String, String> signed = new TreeMap<>();
        params.forEach((key, value) -> {
            if (key.startsWith("vnp_") && !key.equals(SECURE_HASH) && !key.equals(SECURE_HASH_TYPE)) {
                signed.put(key, value);
            }
        });

        byte[] expected = hmacSha512(vnpay.hashSecret(), canonical(signed)).getBytes(US_ASCII);
        return MessageDigest.isEqual(expected, given.trim().toLowerCase(Locale.ROOT).getBytes(US_ASCII));
    }

    /** Chuỗi đem ký (cũng là query string): sắp theo tên, bỏ giá trị rỗng, mã hóa US-ASCII. */
    static String canonical(Map<String, String> params) {
        StringJoiner joined = new StringJoiner("&");
        new TreeMap<>(params).forEach((key, value) -> {
            if (value != null && !value.isEmpty()) {
                joined.add(URLEncoder.encode(key, US_ASCII) + "=" + URLEncoder.encode(value, US_ASCII));
            }
        });
        return joined.toString();
    }

    /** HMAC-SHA512, hex chữ thường. */
    static String hmacSha512(String secret, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA512");
            mac.init(new SecretKeySpec(secret.getBytes(UTF_8), "HmacSHA512"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(UTF_8)));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("HmacSHA512 is not available", ex);
        }
    }

    /** Giờ theo định dạng VNPAY: yyyyMMddHHmmss, giờ Việt Nam. */
    public static String format(Instant instant) {
        return TIME.format(instant.atZone(MessageFormats.VIETNAM));
    }

    /** Đọc giờ VNPAY gửi về (ví dụ {@code vnp_PayDate}); sai định dạng thì bỏ qua. */
    public static Instant parseTime(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.trim(), TIME).atZone(MessageFormats.VIETNAM).toInstant();
        } catch (DateTimeParseException ex) {
            return null;
        }
    }
}
