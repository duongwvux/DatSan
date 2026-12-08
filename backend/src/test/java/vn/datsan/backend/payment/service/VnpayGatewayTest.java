package vn.datsan.backend.payment.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import vn.datsan.backend.payment.config.PaymentProperties;

/** Chữ ký theo cách của VNPAY 2.1.0; giá trị HMAC mẫu tính độc lập bằng Python (hmac, urllib.parse.quote_plus). */
class VnpayGatewayTest {
    private static final String SECRET = "TESTHASHSECRETTESTHASHSECRET1234";

    private final VnpayGateway gateway = new VnpayGateway(new PaymentProperties(
        new PaymentProperties.Vnpay("TESTTMN1", SECRET, "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html",
            "http://localhost:5173/api/v1/payments/vnpay/return"),
        "http://localhost:5173"));

    @Test
    void canonicalStringIsSortedSkipsEmptyValuesAndEncodesSpacesAsPlus() {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("vnp_TxnRef", "DS1ABC");
        params.put("vnp_Amount", "12000000");
        params.put("vnp_OrderInfo", "Thanh toan don DS1");
        params.put("vnp_BankCode", "");

        String canonical = VnpayGateway.canonical(params);

        assertThat(canonical).isEqualTo("vnp_Amount=12000000&vnp_OrderInfo=Thanh+toan+don+DS1&vnp_TxnRef=DS1ABC");
        assertThat(VnpayGateway.hmacSha512("SECRET", canonical)).isEqualTo(
            "2fc932afbd8a1966230d49d31e9e48ce63d9a855c17fd761e418bf2b835ca6a0803e6d98e2a829d085981d645b76a1e6"
                + "24eee7113734b846f62f5e30c0849b90");
    }

    @Test
    void payUrlCarriesTheOrderAndAValidSignature() {
        Instant created = Instant.parse("2026-12-06T03:00:00Z");
        String url = gateway.payUrl(new VnpayGateway.PayRequest(
            "DSAB12CD34XYZ", 120_000, "Thanh toan don dat san DSAB12CD34", "127.0.0.1",
            created, created.plusSeconds(300)));

        assertThat(url).startsWith("https://sandbox.vnpayment.vn/paymentv2/vpcpay.html?");
        Map<String, String> params = query(url);
        assertThat(params)
            .containsEntry("vnp_Version", "2.1.0")
            .containsEntry("vnp_Command", "pay")
            .containsEntry("vnp_TmnCode", "TESTTMN1")
            .containsEntry("vnp_Amount", "12000000")
            .containsEntry("vnp_CurrCode", "VND")
            .containsEntry("vnp_TxnRef", "DSAB12CD34XYZ")
            .containsEntry("vnp_OrderInfo", "Thanh toan don dat san DSAB12CD34")
            .containsEntry("vnp_ReturnUrl", "http://localhost:5173/api/v1/payments/vnpay/return")
            .containsEntry("vnp_IpAddr", "127.0.0.1")
            // Giờ Việt Nam (UTC+7).
            .containsEntry("vnp_CreateDate", "20261206100000")
            .containsEntry("vnp_ExpireDate", "20261206100500");
        assertThat(gateway.verify(params)).isTrue();
    }

    @Test
    void rejectsTamperedDataOtherTerminalsAndMissingSignature() {
        Map<String, String> params = new HashMap<>(Map.of(
            "vnp_TmnCode", "TESTTMN1", "vnp_TxnRef", "DS1ABC", "vnp_Amount", "12000000",
            "vnp_ResponseCode", "00"));
        params.put("vnp_SecureHash", VnpayGateway.hmacSha512(SECRET, VnpayGateway.canonical(params)));
        params.put("vnp_SecureHashType", "HmacSHA512");
        assertThat(gateway.verify(params)).isTrue();

        Map<String, String> upperCase = new HashMap<>(params);
        upperCase.put("vnp_SecureHash", params.get("vnp_SecureHash").toUpperCase());
        assertThat(gateway.verify(upperCase)).isTrue();

        Map<String, String> tampered = new HashMap<>(params);
        tampered.put("vnp_Amount", "100");
        assertThat(gateway.verify(tampered)).isFalse();

        Map<String, String> otherTerminal = new HashMap<>(params);
        otherTerminal.put("vnp_TmnCode", "OTHER");
        assertThat(gateway.verify(otherTerminal)).isFalse();

        Map<String, String> unsigned = new HashMap<>(params);
        unsigned.remove("vnp_SecureHash");
        assertThat(gateway.verify(unsigned)).isFalse();
    }

    @Test
    void readsVietnamTimeFromVnpay() {
        assertThat(VnpayGateway.parseTime("20261206100500")).isEqualTo(Instant.parse("2026-12-06T03:05:00Z"));
        assertThat(VnpayGateway.parseTime("bad")).isNull();
    }

    private static Map<String, String> query(String url) {
        Map<String, String> params = new HashMap<>();
        for (String pair : URI.create(url).getRawQuery().split("&")) {
            String[] parts = pair.split("=", 2);
            params.put(parts[0], URLDecoder.decode(parts[1], StandardCharsets.US_ASCII));
        }
        return params;
    }
}
