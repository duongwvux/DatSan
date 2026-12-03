package vn.datsan.backend.auth.controller;

import java.util.UUID;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import vn.datsan.backend.auth.dto.ChangePasswordRequest;
import vn.datsan.backend.auth.service.PasswordService;
import vn.datsan.backend.auth.web.RefreshCookies;

/**
 * Đổi mật khẩu nằm dưới /users/me nhưng thuộc auth vì thao tác trên credential và
 * phiên. Sau khi đổi, mọi phiên bị thu hồi và người dùng phải đăng nhập lại.
 */
@RestController
@RequestMapping("/api/v1/users/me")
@RequiredArgsConstructor
public class PasswordChangeController {
    private final PasswordService passwords;
    private final RefreshCookies refreshCookies;

    @PostMapping("/password-changes")
    public ResponseEntity<Void> changePassword(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ChangePasswordRequest request
    ) {
        passwords.change(
            UUID.fromString(jwt.getSubject()),
            request.currentPassword(),
            request.newPassword()
        );

        return ResponseEntity.noContent()
            .header(HttpHeaders.SET_COOKIE, refreshCookies.clear().toString())
            .build();
    }
}
