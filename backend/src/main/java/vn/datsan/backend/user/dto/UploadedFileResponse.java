package vn.datsan.backend.user.dto;

import java.util.UUID;

import vn.datsan.backend.user.entity.StoredFile;

/** Khớp {@code UploadedFile} ở frontend; tệp riêng tư không có URL (use-case-api.md mục 7). */
public record UploadedFileResponse(
    UUID id,
    String fileName,
    String contentType,
    long sizeBytes,
    String url
) {
    public static UploadedFileResponse from(StoredFile file) {
        return new UploadedFileResponse(
            file.getId(),
            file.getOriginalName(),
            file.getMimeType(),
            file.getByteSize() == null ? 0 : file.getByteSize(),
            file.publicUrl()
        );
    }
}
