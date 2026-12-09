package vn.datsan.backend.stats.dto;

import java.time.Instant;
import java.util.UUID;

import vn.datsan.backend.stats.entity.CommissionStatementStatus;

public record CommissionStatementResponse(
        UUID id,
        String month,
        long totalReceived,
        long commissionAmount,
        CommissionStatementStatus status,
        Instant issuedAt,
        Instant dueAt,
        RemittanceItem remittance
) {
    public record RemittanceItem(
            long amount,
            Instant remittedAt,
            String transferReference
    ) {
    }
}
