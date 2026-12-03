package vn.datsan.backend.auth.service;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.auth.dto.SignInMethodsResponse;
import vn.datsan.backend.auth.entity.OAuthIdentity;
import vn.datsan.backend.auth.repository.OAuthIdentityRepository;
import vn.datsan.backend.auth.repository.PasswordCredentialRepository;

@Service
@RequiredArgsConstructor
public class SignInMethodsService {
    private final PasswordCredentialRepository credentials;
    private final OAuthIdentityRepository identities;

    @Transactional(readOnly = true)
    public SignInMethodsResponse forUser(UUID userId) {
        return new SignInMethodsResponse(
            credentials.existsById(userId),
            identities.findAllByUserId(userId).stream()
                .map(OAuthIdentity::getProvider)
                .sorted()
                .toList()
        );
    }
}
