package vn.datsan.backend.user.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.common.exception.ApiException;
import vn.datsan.backend.common.exception.BusinessValidationException;
import vn.datsan.backend.common.exception.FieldErrorResponse;
import vn.datsan.backend.common.exception.ResourceNotFoundException;
import vn.datsan.backend.user.config.UploadProperties;
import vn.datsan.backend.user.entity.FilePurpose;
import vn.datsan.backend.user.entity.StoredFile;
import vn.datsan.backend.user.repository.StoredFileRepository;

/**
 * Tải tệp lên và tải về. Các module khác dùng {@link #requireOwnUpload} để nhận id tệp
 * trong request (ảnh đại diện, giấy tờ hồ sơ chủ sân, bằng chứng báo cáo).
 */
@Service
@RequiredArgsConstructor
public class UploadService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int MAX_NAME_LENGTH = 255;

    private final StoredFileRepository files;
    private final FileStorage storage;
    private final UploadProperties properties;
    private final Clock clock;

    @Transactional
    public StoredFile upload(UUID uploaderId, MultipartFile file, FilePurpose purpose) {
        if (file == null || file.isEmpty()) {
            throw new BusinessValidationException(List.of(
                new FieldErrorResponse("file", "REQUIRED", "Vui lòng chọn tệp.")
            ));
        }

        if (file.getSize() > properties.maxFileSize().toBytes()) {
            throw fileTooLarge();
        }

        String mimeType = detectType(file)
            .filter(purpose.allowedMimeTypes()::contains)
            .orElseThrow(() -> new ApiException(
                HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "UNSUPPORTED_MEDIA_TYPE",
                purpose.isPrivate()
                    ? "Chỉ nhận ảnh JPEG, PNG, WebP hoặc tệp PDF."
                    : "Chỉ nhận ảnh JPEG, PNG hoặc WebP."
            ));

        UUID id = UUID.randomUUID();
        StoredFile stored = StoredFile.upload(
            id,
            purpose,
            purpose.isPrivate() ? newAccessKey() : null,
            safeName(file.getOriginalFilename()),
            mimeType,
            file.getSize(),
            uploaderId,
            clock.instant()
        );

        try (InputStream content = file.getInputStream()) {
            storage.store(id, content);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }

        try {
            return files.saveAndFlush(stored);
        } catch (RuntimeException ex) {
            storage.deleteQuietly(id);
            throw ex;
        }
    }

    /**
     * Tệp công khai: ai cũng tải được. Tệp riêng tư: người tải lên, quản trị viên, hoặc
     * người có đường dẫn kèm khóa (do API của module có quyền trả ra). Không đủ quyền thì
     * trả 404 như tệp không tồn tại.
     */
    @Transactional(readOnly = true)
    public Download open(UUID fileId, String key, UUID viewerId, boolean viewerIsAdmin) {
        StoredFile file = files.findById(fileId).orElseThrow(UploadService::notFound);

        boolean allowed = !file.isPrivate()
            || file.isOwnedBy(viewerId)
            || viewerIsAdmin
            || keyMatches(file.getAccessKey(), key);

        if (!allowed || !storage.exists(fileId)) {
            throw notFound();
        }

        return new Download(file, storage.load(fileId));
    }

    /**
     * Tệp do chính người dùng tải lên với đúng mục đích; sai thì báo lỗi tại field {@code field}.
     */
    @Transactional(readOnly = true)
    public StoredFile requireOwnUpload(UUID ownerId, UUID fileId, FilePurpose purpose, String field) {
        return files.findById(fileId)
            .filter(file -> file.isOwnedBy(ownerId) && file.getPurpose() == purpose)
            .orElseThrow(() -> new BusinessValidationException(List.of(
                new FieldErrorResponse(field, "RESOURCE_NOT_FOUND", "Không tìm thấy tệp đã tải lên.")
            )));
    }

    @Transactional(readOnly = true)
    public List<StoredFile> findAll(List<UUID> fileIds) {
        return files.findAllById(fileIds);
    }

    public record Download(StoredFile file, Resource content) {
    }

    private static Optional<String> detectType(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {
            return FileTypeDetector.detect(in.readNBytes(FileTypeDetector.HEADER_BYTES));
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    /** Chỉ giữ tên tệp (bỏ đường dẫn) và bỏ ký tự điều khiển; tên chỉ để hiển thị. */
    static String safeName(String original) {
        if (original == null) {
            return "tep";
        }

        String name = original.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1)
            .replaceAll("\\p{Cntrl}", "")
            .strip();

        if (name.isEmpty()) {
            return "tep";
        }

        return name.length() > MAX_NAME_LENGTH ? name.substring(name.length() - MAX_NAME_LENGTH) : name;
    }

    private static String newAccessKey() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    private static boolean keyMatches(String expected, String actual) {
        return expected != null && actual != null && MessageDigest.isEqual(
            expected.getBytes(StandardCharsets.UTF_8),
            actual.getBytes(StandardCharsets.UTF_8)
        );
    }

    public static ApiException fileTooLarge() {
        return new ApiException(
            HttpStatus.CONTENT_TOO_LARGE,
            "FILE_TOO_LARGE",
            "Tệp vượt quá 5 MB."
        );
    }

    private static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("Không tìm thấy tệp.");
    }
}
