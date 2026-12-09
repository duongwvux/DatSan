package vn.datsan.backend.venue.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import vn.datsan.backend.venue.entity.CourtPriceRule;
import vn.datsan.backend.venue.entity.PriceRuleKind;

public record PriceRuleResponse(
        UUID id,
        UUID courtId,
        PriceRuleKind kind,
        List<Integer> daysOfWeek,
        LocalDate date,
        String startTime,
        String endTime,
        long pricePerHour
) {
    public static PriceRuleResponse from(CourtPriceRule rule) {
        List<Integer> days = rule.getKind() == PriceRuleKind.WEEKDAY
                ? rule.getDaysOfWeek().stream().sorted().toList()
                : null;
        return new PriceRuleResponse(
                rule.getId(),
                rule.getCourtId(),
                rule.getKind(),
                days,
                rule.getKind() == PriceRuleKind.HOLIDAY ? rule.getHolidayDate() : null,
                formatMinute(rule.resolvedStartMinute()),
                formatMinute(rule.resolvedEndMinute()),
                rule.pricePerHourVnd()
        );
    }

    public static String formatMinute(int minute) {
        return "%02d:%02d".formatted(minute / 60, minute % 60);
    }
}
