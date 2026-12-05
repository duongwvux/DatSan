package vn.datsan.backend.notification.dto;

import java.util.List;

import vn.datsan.backend.common.web.PageResponse;

/** GET /notifications: dạng phân trang chung, thêm số chưa đọc để hiện trên chuông. */
public record NotificationPageResponse(
        List<NotificationResponse> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        long unreadCount
) {

    public static NotificationPageResponse of(PageResponse<NotificationResponse> page, long unreadCount) {
        return new NotificationPageResponse(
            page.items(), page.page(), page.size(), page.totalElements(), page.totalPages(), unreadCount);
    }
}
