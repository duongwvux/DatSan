package vn.datsan.backend.payment.service;

import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.payment.config.PaymentProperties;

/**
 * Mọi địa điểm dùng chung tài khoản trong {@code datsan.payment.default-payout}: đúng với môi trường
 * demo một tài khoản SePay (Q16), cho tới khi TV4 có tài khoản nhận tiền theo từng địa điểm.
 */
@Component
@RequiredArgsConstructor
public class ConfiguredPayoutAccountResolver implements PayoutAccountResolver {
    private final PaymentProperties properties;

    @Override
    public Optional<PayoutAccount> resolve(UUID venueId) {
        PaymentProperties.Payout payout = properties.defaultPayout();

        if (!payout.isConfigured()) {
            return Optional.empty();
        }

        return Optional.of(new PayoutAccount(
            null,
            payout.bankBin().trim(),
            payout.bankName().isBlank() ? payout.bankBin().trim() : payout.bankName().trim(),
            payout.accountNumber().trim(),
            payout.accountHolder().trim()
        ));
    }
}
