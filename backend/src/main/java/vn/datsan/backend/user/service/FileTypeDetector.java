package vn.datsan.backend.user.service;

import java.util.Arrays;
import java.util.Optional;

import vn.datsan.backend.user.entity.FilePurpose;

/**
 * Nhận diện loại tệp từ các byte đầu (magic number), không tin Content-Type hay đuôi tệp
 * người dùng gửi (use-case-api.md mục 7: kiểm tra nội dung thực của tệp).
 */
final class FileTypeDetector {
    static final int HEADER_BYTES = 12;

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final byte[] RIFF = {'R', 'I', 'F', 'F'};
    private static final byte[] WEBP = {'W', 'E', 'B', 'P'};
    private static final byte[] PDF = {'%', 'P', 'D', 'F', '-'};

    private FileTypeDetector() {
    }

    static Optional<String> detect(byte[] header) {
        if (startsWith(header, 0, JPEG)) {
            return Optional.of(FilePurpose.JPEG);
        }
        if (startsWith(header, 0, PNG)) {
            return Optional.of(FilePurpose.PNG);
        }
        if (startsWith(header, 0, RIFF) && startsWith(header, 8, WEBP)) {
            return Optional.of(FilePurpose.WEBP);
        }
        if (startsWith(header, 0, PDF)) {
            return Optional.of(FilePurpose.PDF);
        }
        return Optional.empty();
    }

    private static boolean startsWith(byte[] data, int offset, byte[] prefix) {
        return data.length >= offset + prefix.length
            && Arrays.equals(data, offset, offset + prefix.length, prefix, 0, prefix.length);
    }
}
