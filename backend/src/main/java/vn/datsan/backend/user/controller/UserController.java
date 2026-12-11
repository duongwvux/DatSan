package vn.datsan.backend.user.controller;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import vn.datsan.backend.common.exception.ApiException;
import vn.datsan.backend.user.dto.CurrentUserResponse;
import vn.datsan.backend.user.dto.UpdateProfileRequest;
import vn.datsan.backend.user.service.UserAccountService;
import vn.datsan.backend.user.service.UserProfileService;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {
    private final UserAccountService users;
    private final UserProfileService profiles;

    @GetMapping("/me")
    public CurrentUserResponse me(@AuthenticationPrincipal Jwt jwt) {
        UUID userId = UUID.fromString(jwt.getSubject());

        return users.findById(userId)
            .map(CurrentUserResponse::from)
            .orElseThrow(() -> new ApiException(
                HttpStatus.UNAUTHORIZED,
                "INVALID_TOKEN",
                "Phiên đăng nhập không hợp lệ."
            ));
    }

    /** UC-03: sửa hồ sơ; không sửa email, vai trò, trạng thái. */
    @PatchMapping("/me")
    public CurrentUserResponse updateMe(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdateProfileRequest request
    ) {
        return CurrentUserResponse.from(
            profiles.update(UUID.fromString(jwt.getSubject()), request)
        );
    }
}
