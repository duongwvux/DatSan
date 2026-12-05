package vn.datsan.backend.booking.controller;

import java.time.LocalDate;
import java.util.UUID;

import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import vn.datsan.backend.booking.dto.CourtAvailability;
import vn.datsan.backend.booking.service.CourtAvailabilityService;

@RestController
@RequiredArgsConstructor
public class CourtAvailabilityController {
    private final CourtAvailabilityService availability;

    @GetMapping("/api/v1/courts/{id}/availability")
    public CourtAvailability getAvailability(@PathVariable UUID id,
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate date) {
        return availability.forDate(id, date);
    }
}
