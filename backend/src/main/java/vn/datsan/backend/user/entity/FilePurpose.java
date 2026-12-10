package vn.datsan.backend.user.entity;

import java.util.Set;

/**
 * Mục đích của tệp tải lên, khớp {@code UploadPurpose} ở frontend (shared/api/upload.ts).
 * Ảnh là tệp công khai; giấy tờ, chứng từ và bằng chứng báo cáo là tệp riêng tư (use-case-api.md mục 7).
 */
public enum FilePurpose {
    AVATAR(false),
    VENUE_IMAGE(false),
    REVIEW_IMAGE(false),
    ANNOUNCEMENT_IMAGE(false),
    OWNER_DOCUMENT(true),
    REFUND_PROOF(true),
    REPORT_EVIDENCE(true);

    public static final String JPEG = "image/jpeg";
    public static final String PNG = "image/png";
    public static final String WEBP = "image/webp";
    public static final String PDF = "application/pdf";

    private static final Set<String> IMAGES = Set.of(JPEG, PNG, WEBP);
    private static final Set<String> IMAGES_AND_PDF = Set.of(JPEG, PNG, WEBP, PDF);

    private final boolean isPrivate;

    FilePurpose(boolean isPrivate) {
        this.isPrivate = isPrivate;
    }

    public boolean isPrivate() {
        return isPrivate;
    }

    /** Ảnh chỉ nhận JPEG/PNG/WebP; giấy tờ nhận thêm PDF. */
    public Set<String> allowedMimeTypes() {
        return isPrivate ? IMAGES_AND_PDF : IMAGES;
    }
}
