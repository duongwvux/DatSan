package vn.datsan.backend.payment.service;

import java.util.Map;

/** Diễn giải {@code vnp_ResponseCode} cho người dùng, theo bảng mã lỗi của VNPAY. */
public final class VnpayResponseCodes {
    public static final String SUCCESS = "00";

    private static final Map<String, String> MESSAGES = Map.ofEntries(
        Map.entry("07", "Giao dịch bị nghi ngờ gian lận, đang chờ ngân hàng xác minh."),
        Map.entry("09", "Thẻ hoặc tài khoản chưa đăng ký dịch vụ Internet Banking."),
        Map.entry("10", "Xác thực thông tin thẻ hoặc tài khoản sai quá 3 lần."),
        Map.entry("11", "Đã hết thời gian chờ thanh toán."),
        Map.entry("12", "Thẻ hoặc tài khoản đang bị khóa."),
        Map.entry("13", "Nhập sai mã OTP."),
        // Sandbox trả mã này khi khách để quá giờ trên trang VNPAY (thử ngày 09/12/2026).
        Map.entry("15", "Đã hết thời gian chờ thanh toán."),
        Map.entry("24", "Bạn đã hủy giao dịch."),
        Map.entry("51", "Tài khoản không đủ số dư."),
        Map.entry("65", "Tài khoản đã vượt hạn mức giao dịch trong ngày."),
        Map.entry("75", "Ngân hàng thanh toán đang bảo trì."),
        Map.entry("79", "Nhập sai mật khẩu thanh toán quá số lần cho phép.")
    );

    private VnpayResponseCodes() {
    }

    public static String describe(String code) {
        return code == null ? "Giao dịch không thành công." : MESSAGES.getOrDefault(code, "Giao dịch không thành công.");
    }
}
