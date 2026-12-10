package vn.datsan.backend.user.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import vn.datsan.backend.user.config.UploadProperties;

/** Lưu nội dung tệp trên đĩa, mỗi tệp một file đặt tên theo id (không dùng tên người dùng gửi). */
@Component
public class FileStorage {
    private static final Logger log = LoggerFactory.getLogger(FileStorage.class);

    private final Path root;

    public FileStorage(UploadProperties properties) {
        this.root = properties.dir().toAbsolutePath().normalize();
    }

    /** Ghi ra file tạm rồi đổi tên, để không bao giờ để lại file ghi dở dưới tên thật. */
    public void store(UUID id, InputStream content) {
        try {
            Files.createDirectories(root);
            Path temp = Files.createTempFile(root, "upload-", ".part");
            try {
                Files.copy(content, temp, StandardCopyOption.REPLACE_EXISTING);
                Files.move(temp, pathOf(id), StandardCopyOption.ATOMIC_MOVE);
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException ex) {
            throw new UncheckedIOException("Cannot store upload " + id, ex);
        }
    }

    public Resource load(UUID id) {
        return new FileSystemResource(pathOf(id));
    }

    public boolean exists(UUID id) {
        return Files.isRegularFile(pathOf(id));
    }

    public void deleteQuietly(UUID id) {
        try {
            Files.deleteIfExists(pathOf(id));
        } catch (IOException ex) {
            log.warn("Cannot delete upload {}", id, ex);
        }
    }

    private Path pathOf(UUID id) {
        return root.resolve(id.toString());
    }
}
