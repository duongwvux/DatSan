package vn.datsan.backend.stats.dto;

import java.time.LocalDate;
import java.util.List;

public record OwnerStatisticsResponse(
        LocalDate from,
        LocalDate to,
        StatisticsGranularity granularity,
        long totalInvoiced,
        long actualReceived,
        long refundedAmount,
        long commissionDue,
        int bookingCount,
        int cancelledCount,
        double cancellationRate,
        double occupancyRate,
        int pendingApprovalCount,
        List<StatisticsPointResponse> series
) {
}
