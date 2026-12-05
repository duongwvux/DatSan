package vn.datsan.backend.payment.entity;

/** Đơn thành viên: PENDING → OWNER_CONFIRMED → COMPLETED (cần cả hai xác nhận). */
public enum RefundStatus {
    PENDING,
    OWNER_CONFIRMED,
    COMPLETED
}
