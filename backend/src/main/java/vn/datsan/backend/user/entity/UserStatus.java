package vn.datsan.backend.user.entity;

/** LOCKED là khóa do admin; khóa tạm vì sai mật khẩu nằm ở login_attempts. */
public enum UserStatus {
    ACTIVE,
    LOCKED
}
