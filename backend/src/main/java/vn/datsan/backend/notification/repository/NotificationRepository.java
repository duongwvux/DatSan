package vn.datsan.backend.notification.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import vn.datsan.backend.notification.entity.Notification;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    Page<Notification> findByRecipientAccountId(UUID recipientAccountId, Pageable pageable);

    long countByRecipientAccountIdAndReadAtIsNull(UUID recipientAccountId);

    Optional<Notification> findByIdAndRecipientAccountId(UUID id, UUID recipientAccountId);
}
