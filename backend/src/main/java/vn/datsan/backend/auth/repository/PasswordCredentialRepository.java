package vn.datsan.backend.auth.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import vn.datsan.backend.auth.entity.PasswordCredential;

public interface PasswordCredentialRepository extends JpaRepository<PasswordCredential, UUID> {
}
