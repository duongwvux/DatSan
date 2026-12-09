package vn.datsan.backend.admin.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import vn.datsan.backend.admin.entity.OwnerApplicationDocument;

public interface OwnerApplicationDocumentRepository extends JpaRepository<OwnerApplicationDocument, UUID> {

    List<OwnerApplicationDocument> findByApplicationIdOrderByUploadedAtAsc(UUID applicationId);

    List<OwnerApplicationDocument> findByApplicationIdInOrderByUploadedAtAsc(Collection<UUID> applicationIds);
}
