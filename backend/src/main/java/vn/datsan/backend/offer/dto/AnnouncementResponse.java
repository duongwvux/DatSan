package vn.datsan.backend.offer.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import vn.datsan.backend.offer.entity.ContentStatus;

/** Khớp {@code Announcement} ở frontend (entities/offer). */
public record AnnouncementResponse(
    UUID id,
    UUID venueId,
    String venueName,
    String title,
    String content,
    List<String> imageUrls,
    ContentStatus status,
    String rejectionReason,
    Instant createdAt,
    Instant approvedAt,
    Instant visibleUntil
) {
}
