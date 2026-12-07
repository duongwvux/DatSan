package vn.datsan.backend.payment.entity;

/** Kết quả của một lần thanh toán qua cổng, độc lập với trạng thái đơn. */
public enum PaymentRequestStatus {
    /** Đã tạo link, chưa nhận kết quả từ cổng. */
    PENDING,
    /** Cổng báo trừ tiền thành công. */
    SUCCEEDED,
    /** Khách hủy, thẻ lỗi, hết hạn chờ…: không trừ tiền, có thể thanh toán lại bằng yêu cầu mới. */
    FAILED
}
