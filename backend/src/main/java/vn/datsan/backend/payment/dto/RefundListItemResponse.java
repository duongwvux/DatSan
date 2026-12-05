package vn.datsan.backend.payment.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import vn.datsan.backend.payment.entity.RefundReason;
import vn.datsan.backend.payment.entity.RefundStatus;

/**
 * Phần tử danh sách hoàn tiền ở khu vực chủ sân và quản trị, khớp {@code RefundListItem}
 * của frontend: các trường của RefundResponse, thêm thông tin đơn và các bên.
 *
 * @param member         thành viên (hoặc Guest với đơn đặt hộ); accountCode null tới khi
 *                       module user có mã tài khoản (Q03)
 * @param resolutionDueAt hạn quản trị viên xử lý: escalatedAt + 48h
 */
public record RefundListItemResponse(
        UUID id,
        UUID bookingId,
        RefundReason reason,
        long amountDue,
        RefundStatus status,
        Instant dueAt,
        Instant ownerConfirmedAt,
        Instant memberConfirmedAt,
        Instant escalatedAt,
        Long refundedAmount,
        Instant refundedAt,
        String transferReference,
        String bookingCode,
        String venueName,
        String courtName,
        Instant startAt,
        MemberParty member,
        OwnerParty owner,
        Instant resolutionDueAt,
        Resolution resolution
) {

    public record MemberParty(String fullName, String accountCode, String phone) {
    }

    public record OwnerParty(String fullName, String phone) {
    }

    public record Resolution(String note, List<String> contactedParties, Instant resolvedAt) {
    }
}
