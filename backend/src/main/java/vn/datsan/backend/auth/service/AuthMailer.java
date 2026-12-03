package vn.datsan.backend.auth.service;

/**
 * Cổng gửi email của auth. Auth sở hữu mục đích và hạn token; việc vận chuyển,
 * template và retry thuộc module notification (TV3). Khi TV3 có bản gửi thật,
 * khai báo bean triển khai interface này để thay bản ghi log mặc định.
 */
public interface AuthMailer {

    void sendEmailVerification(String email, String link);

    void sendPasswordReset(String email, String link);
}
