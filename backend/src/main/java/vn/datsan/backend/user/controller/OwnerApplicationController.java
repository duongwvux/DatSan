package vn.datsan.backend.user.controller;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import vn.datsan.backend.user.dto.OwnerApplicationRequest;
import vn.datsan.backend.user.dto.OwnerApplicationResponse;
import vn.datsan.backend.user.service.OwnerApplicationService;

/** UC-04: thành viên nộp và theo dõi hồ sơ xin làm chủ sân. */
@RestController
@RequestMapping("/api/v1/owner-applications")
@RequiredArgsConstructor
public class OwnerApplicationController {
    private final OwnerApplicationService applications;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OwnerApplicationResponse submit(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody OwnerApplicationRequest request
    ) {
        return OwnerApplicationResponse.from(
            applications.submit(UUID.fromString(jwt.getSubject()), request)
        );
    }

    @GetMapping("/me")
    public OwnerApplicationResponse mine(@AuthenticationPrincipal Jwt jwt) {
        return OwnerApplicationResponse.from(applications.latest(UUID.fromString(jwt.getSubject())));
    }
}
