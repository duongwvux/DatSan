package vn.datsan.backend.user.config;

import java.nio.file.Path;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;

/**
 * Cấu hình tải tệp, tiền tố {@code datsan.upload}.
 *
 * @param dir thư mục lưu nội dung tệp; trong Docker gắn volume để không mất tệp khi tạo lại container
 * @param maxFileSize giới hạn một tệp (use-case-api.md mục 7: 5 MiB)
 */
@ConfigurationProperties("datsan.upload")
public record UploadProperties(
    @DefaultValue("data/uploads") Path dir,
    @DefaultValue("5MB") DataSize maxFileSize
) {
}
