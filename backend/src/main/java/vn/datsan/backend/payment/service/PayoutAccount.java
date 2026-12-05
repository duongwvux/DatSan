package vn.datsan.backend.payment.service;

import java.util.UUID;

/**
 * Tài khoản ngân hàng nhận tiền của địa điểm.
 *
 * @param id null khi lấy từ cấu hình chung chứ không phải bảng venue_payout_accounts
 */
public record PayoutAccount(
        UUID id,
        String bankBin,
        String bankName,
        String accountNumber,
        String accountHolder
) {
}
