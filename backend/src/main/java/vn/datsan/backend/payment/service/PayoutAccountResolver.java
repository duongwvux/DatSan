package vn.datsan.backend.payment.service;

import java.util.Optional;
import java.util.UUID;

/**
 * Tìm tài khoản nhận tiền của một địa điểm (Q16). Bảng venue_payout_accounts thuộc module venue
 * (TV4): khi có, TV4 khai báo một bean {@code @Primary} triển khai interface này để thay bản đọc
 * cấu hình chung {@link ConfiguredPayoutAccountResolver}.
 */
public interface PayoutAccountResolver {

    Optional<PayoutAccount> resolve(UUID venueId);
}
