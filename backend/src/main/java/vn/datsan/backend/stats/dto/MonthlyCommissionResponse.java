package vn.datsan.backend.stats.dto;

import java.util.List;

public record MonthlyCommissionResponse(
        String month,
        double rate,
        long totalReceived,
        long totalCommission,
        List<CommissionLineResponse> lines
) {
}
