package vn.datsan.backend.stats.dto;

import java.time.LocalDate;

public record StatisticsPointResponse(
        LocalDate period,
        long invoicedAmount,
        long actualReceived,
        int bookingCount
) {
}
