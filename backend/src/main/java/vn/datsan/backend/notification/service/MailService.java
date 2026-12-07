package vn.datsan.backend.notification.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Gửi email văn bản thuần, bất đồng bộ để không làm chậm request (webhook, tác vụ nền).
 * Khi chưa cấu hình SMTP ({@code MAIL_HOST} trống) thì chỉ ghi log để thử ở máy dev; nội dung
 * có thể chứa link một lần nên không dùng chế độ này ở production. Lỗi gửi chỉ ghi log,
 * không làm hỏng nghiệp vụ.
 */
@Service
public class MailService {
    private static final Logger log = LoggerFactory.getLogger(MailService.class);
    static final String FALLBACK_FROM = "DatSan <no-reply@datsan.local>";

    private final ObjectProvider<JavaMailSender> senders;
    private final boolean smtpConfigured;
    private final String from;

    public MailService(
            ObjectProvider<JavaMailSender> senders,
            // Spring Boot vẫn tạo JavaMailSender khi host là chuỗi rỗng (ví dụ biến môi trường
            // trống do docker compose truyền vào), nên phải tự kiểm tra host.
            @Value("${spring.mail.host:}") String host,
            @Value("${spring.mail.username:}") String username,
            @Value("${datsan.mail.from:}") String from
    ) {
        this.senders = senders;
        this.smtpConfigured = !host.isBlank();
        this.from = !from.isBlank() ? from.strip()
            : !username.isBlank() ? "DatSan <" + username.strip() + ">"
            : FALLBACK_FROM;
    }

    @Async
    public void send(String to, String subject, String body) {
        JavaMailSender sender = smtpConfigured ? senders.getIfAvailable() : null;

        if (sender == null) {
            log.info("[DEV MAIL] to={}, subject={}\n{}", to, subject, body);
            return;
        }

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(body);
            sender.send(message);
        } catch (RuntimeException ex) {
            // Chỉ ghi loại lỗi: message của thư viện mail có thể chứa nội dung thư.
            log.error("Failed to send email: subject={}, error={}", subject, ex.getClass().getName());
        }
    }
}
