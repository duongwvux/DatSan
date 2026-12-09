package vn.datsan.backend.user.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import vn.datsan.backend.user.entity.StoredFile;

public interface StoredFileRepository extends JpaRepository<StoredFile, UUID> {
}
