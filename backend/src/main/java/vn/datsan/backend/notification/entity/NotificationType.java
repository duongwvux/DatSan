package vn.datsan.backend.notification.entity;

/** Khớp {@code NotificationType} của frontend (entities/notification). */
public enum NotificationType {
    BOOKING_PAID,
    BOOKING_CONFIRMED,
    BOOKING_REJECTED,
    BOOKING_CANCELLED,
    BOOKING_EXPIRED,
    BOOKING_PENDING_APPROVAL,
    BOOKING_RESULT_REMINDER,
    REVIEW_CREATED,
    REFUND_UPDATED,
    REFUND_ESCALATED,
    OWNER_APPLICATION_DECIDED,
    CONTENT_DECIDED,
    SYSTEM
}
