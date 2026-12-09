package vn.datsan.backend.admin.repository;

import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import vn.datsan.backend.admin.entity.OwnerApplication;
import vn.datsan.backend.admin.entity.OwnerApplicationStatus;

public interface OwnerApplicationRepository extends JpaRepository<OwnerApplication, UUID> {

    Page<OwnerApplication> findAllByOrderBySubmittedAtDesc(Pageable pageable);

    Page<OwnerApplication> findByStatusOrderBySubmittedAtDesc(OwnerApplicationStatus status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from OwnerApplication a where a.id = :id")
    Optional<OwnerApplication> findForUpdateById(UUID id);
}
