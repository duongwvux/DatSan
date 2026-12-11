package vn.datsan.backend.offer.service;

import java.util.List;

import org.springframework.http.HttpStatus;

import vn.datsan.backend.common.exception.ApiException;
import vn.datsan.backend.common.exception.BusinessValidationException;
import vn.datsan.backend.common.exception.FieldErrorResponse;
import vn.datsan.backend.offer.dto.ContentDecisionRequest;
import vn.datsan.backend.offer.entity.ContentStatus;

/** Quy tắc chung khi quản trị viên duyệt mã giảm giá và thông báo (UC-19). */
final class ContentDecisions {
    static final String ADMIN_LINK = "/admin/content";
    static final String OWNER_LINK = "/owner/offers";

    private ContentDecisions() {
    }

    /** Lý do đã cắt khoảng trắng khi từ chối; bắt buộc có. Null khi duyệt. */
    static String rejectionReason(ContentDecisionRequest request) {
        if (request.decision() != ContentDecisionRequest.Decision.REJECTED) {
            return null;
        }
        String reason = request.reason() == null ? "" : request.reason().strip();
        if (reason.isEmpty()) {
            throw new BusinessValidationException(List.of(
                new FieldErrorResponse("reason", "REQUIRED", "Vui lòng nhập lý do từ chối.")
            ));
        }
        return reason;
    }

    /** Chỉ nội dung đang chờ mới được duyệt; quyết định đã có thì không đổi được. */
    static void requirePending(ContentStatus status) {
        if (status != ContentStatus.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT, "CONTENT_ALREADY_DECIDED", "Nội dung này đã được xử lý.");
        }
    }

    /** Tiêu đề thông báo (notifications.title) tối đa 200 ký tự: rút gọn phần trích dẫn. */
    static String excerpt(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 1) + "…";
    }

    static String verdict(ContentDecisionRequest.Decision decision) {
        return decision == ContentDecisionRequest.Decision.APPROVED ? "đã được duyệt" : "bị từ chối";
    }
}
