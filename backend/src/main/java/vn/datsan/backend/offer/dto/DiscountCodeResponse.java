package vn.datsan.backend.offer.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import vn.datsan.backend.offer.entity.ContentStatus;

/** Khớp {@code DiscountCode} ở frontend (entities/offer). */
public record DiscountCodeResponse(
    UUID id,
    String code,
    List<UUID> courtIds,
    List<String> courtNames,
    LocalDate validFrom,
    LocalDate validTo,
    int percentOff,
    ContentStatus status,
    String rejectionReason,
    String venueName,
    Instant createdAt
) {
}
