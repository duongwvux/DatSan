package vn.datsan.backend.notification.service;

import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.auth.service.AuthMailer;

/**
 * Bản gửi thật cho cổng email của auth (TV5 để interface {@link AuthMailer} cho TV3). Có bean này
 * thì {@code LoggingAuthMailer} mặc định của auth không được tạo.
 */
@Component
@RequiredArgsConstructor
public class NotificationAuthMailer implements AuthMailer {
    private final MailService mail;

    @Override
    public void sendEmailVerification(String email, String link) {
        mail.send(email, "Xác thực email tài khoản DatSan", """
            Chào bạn,

            Bấm vào link dưới đây để xác thực email và bắt đầu đặt sân. Link có hiệu lực 24 giờ và chỉ dùng được một lần.

            %s

            Nếu bạn không đăng ký tài khoản DatSan, hãy bỏ qua email này.
            """.formatted(link));
    }

    @Override
    public void sendPasswordReset(String email, String link) {
        mail.send(email, "Đặt lại mật khẩu DatSan", """
            Chào bạn,

            Bấm vào link dưới đây để đặt mật khẩu mới. Link có hiệu lực 15 phút và chỉ dùng được một lần.

            %s

            Nếu bạn không yêu cầu đặt lại mật khẩu, hãy bỏ qua email này; mật khẩu hiện tại vẫn giữ nguyên.
            """.formatted(link));
    }
}
