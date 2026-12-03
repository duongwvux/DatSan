package vn.datsan.backend.auth.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import vn.datsan.backend.auth.entity.OAuthIdentity;

public interface OAuthIdentityRepository extends JpaRepository<OAuthIdentity, UUID> {

    Optional<OAuthIdentity> findByProviderAndIssuerAndSubject(
        String provider,
        String issuer,
        String subject
    );

    List<OAuthIdentity> findAllByUserId(UUID userId);
}
