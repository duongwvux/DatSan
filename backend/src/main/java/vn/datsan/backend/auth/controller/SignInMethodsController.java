package vn.datsan.backend.auth.controller;

import java.util.UUID;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.auth.dto.SignInMethodsResponse;
import vn.datsan.backend.auth.service.SignInMethodsService;

@RestController
@RequestMapping("/api/v1/users/me")
@RequiredArgsConstructor
public class SignInMethodsController {
    private final SignInMethodsService signInMethods;

    @GetMapping("/sign-in-methods")
    public SignInMethodsResponse signInMethods(@AuthenticationPrincipal Jwt jwt) {
        return signInMethods.forUser(UUID.fromString(jwt.getSubject()));
    }
}
