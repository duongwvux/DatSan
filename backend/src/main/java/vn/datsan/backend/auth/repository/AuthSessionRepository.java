package vn.datsan.backend.auth.repository;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import vn.datsan.backend.auth.entity.AuthSession;

public interface AuthSessionRepository extends JpaRepository<AuthSession, UUID> {

    /** Thu hồi mọi phiên chưa bị thu hồi của một người dùng. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update AuthSession s
           set s.revokedAt = :now, s.revokeReason = :reason
         where s.userId = :userId and s.revokedAt is null
        """)
    int revokeAllForUser(
        @Param("userId") UUID userId,
        @Param("now") Instant now,
        @Param("reason") String reason
    );
}
