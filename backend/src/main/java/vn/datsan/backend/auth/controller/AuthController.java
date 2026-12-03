package vn.datsan.backend.auth.controller;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import vn.datsan.backend.auth.dto.CsrfResponse;
import vn.datsan.backend.auth.dto.EmailRequest;
import vn.datsan.backend.auth.dto.LoginRequest;
import vn.datsan.backend.auth.dto.RegisterRequest;
import vn.datsan.backend.auth.dto.RegisterResponse;
import vn.datsan.backend.auth.dto.ResetPasswordRequest;
import vn.datsan.backend.auth.dto.TokenResponse;
import vn.datsan.backend.auth.dto.VerifyEmailRequest;
import vn.datsan.backend.auth.service.LoginService;
import vn.datsan.backend.auth.service.PasswordService;
import vn.datsan.backend.auth.service.RegistrationService;
import vn.datsan.backend.auth.service.SessionService;
import vn.datsan.backend.auth.service.SessionService.IssuedSession;
import vn.datsan.backend.auth.web.CsrfCookies;
import vn.datsan.backend.auth.web.RefreshCookies;
import vn.datsan.backend.common.exception.ApiException;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {
    private final RegistrationService registration;
    private final LoginService loginService;
    private final SessionService sessions;
    private final PasswordService passwords;
    private final RefreshCookies refreshCookies;

    @PostMapping("/register")
    public ResponseEntity<RegisterResponse> register(@Valid @RequestBody RegisterRequest request) {
        registration.register(request);

        return ResponseEntity.status(HttpStatus.CREATED)
            .body(RegisterResponse.pendingVerification(request.email().trim()));
    }

    /** Luôn 202 để không lộ email có tồn tại hay đã xác thực. */
    @PostMapping("/email-verification-requests")
    public ResponseEntity<Void> resendVerification(@Valid @RequestBody EmailRequest request) {
        registration.resendVerification(request.email());

        return ResponseEntity.accepted().build();
    }

    @PostMapping("/email-verifications")
    public ResponseEntity<Void> verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        registration.verifyEmail(request.token());

        return ResponseEntity.noContent().build();
    }

    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        IssuedSession session = loginService.login(request.email(), request.password());

        CsrfCookies.ensureIssued(httpRequest);

        return tokenResponse(session, httpResponse);
    }

    @GetMapping("/csrf")
    public ResponseEntity<CsrfResponse> csrf(CsrfToken token) {
        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(new CsrfResponse(token.getHeaderName(), token.getToken()));
    }

    /** Xác thực bằng cookie refresh; không cần access token còn hạn. */
    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh(
            @CookieValue(name = RefreshCookies.NAME, required = false) String refreshToken,
            HttpServletResponse response
    ) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new ApiException(
                HttpStatus.UNAUTHORIZED,
                "INVALID_TOKEN",
                "Phiên đăng nhập không hợp lệ."
            );
        }

        try {
            return tokenResponse(sessions.rotate(refreshToken), response);
        } catch (ApiException ex) {
            // Phiên không còn dùng được: xóa cookie rồi để handler chung trả lỗi.
            response.addHeader(HttpHeaders.SET_COOKIE, refreshCookies.clear().toString());
            throw ex;
        }
    }

    /** Idempotent: không có phiên vẫn trả 204 và xóa cookie. */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = RefreshCookies.NAME, required = false) String refreshToken
    ) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            sessions.logout(refreshToken);
        }

        return ResponseEntity.noContent()
            .header(HttpHeaders.SET_COOKIE, refreshCookies.clear().toString())
            .build();
    }

    /** Luôn 202 để không lộ email có tồn tại hay có mật khẩu local. */
    @PostMapping("/password-reset-requests")
    public ResponseEntity<Void> requestPasswordReset(@Valid @RequestBody EmailRequest request) {
        passwords.requestReset(request.email());

        return ResponseEntity.accepted().build();
    }

    @PostMapping("/password-resets")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        passwords.reset(request.token(), request.newPassword());

        return ResponseEntity.noContent().build();
    }

    /**
     * Ghi cookie refresh thẳng vào response bằng addHeader. Không đặt qua
     * ResponseEntity.header(SET_COOKIE): Spring chép header của entity bằng put nên
     * xóa mất cookie XSRF-TOKEN mà CsrfCookies.ensureIssued đã thêm trước đó.
     */
    private ResponseEntity<TokenResponse> tokenResponse(
            IssuedSession session,
            HttpServletResponse response
    ) {
        response.addHeader(
            HttpHeaders.SET_COOKIE,
            refreshCookies.create(session.refreshToken(), session.sessionExpiresAt()).toString()
        );

        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(new TokenResponse(
                session.accessToken(),
                "Bearer",
                session.expiresInSeconds()
            ));
    }
}
