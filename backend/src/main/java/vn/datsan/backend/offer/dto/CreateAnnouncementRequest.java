package vn.datsan.backend.offer.dto;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** POST /owner/announcements (UC-14); ảnh tải lên trước với mục đích ANNOUNCEMENT_IMAGE, tối đa 5 ảnh. */
public record CreateAnnouncementRequest(
    @NotBlank @Size(max = 255) String title,
    @NotBlank @Size(max = 5000) String content,
    @Size(max = 5) List<@NotNull UUID> imageUploadIds
) {
}
