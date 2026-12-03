package vn.datsan.backend.auth.repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import vn.datsan.backend.auth.entity.OneTimeToken;

public interface OneTimeTokenRepository extends JpaRepository<OneTimeToken, UUID> {

    /** Khóa dòng để hai request cùng token chỉ một request tiêu thụ được. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from OneTimeToken t where t.tokenHash = :tokenHash")
    Optional<OneTimeToken> findForUpdateByTokenHash(@Param("tokenHash") String tokenHash);

    Optional<OneTimeToken> findFirstByUserIdAndPurposeOrderByCreatedAtDesc(
        UUID userId,
        OneTimeToken.Purpose purpose
    );

    /** Vô hiệu các token còn hiệu lực cùng mục đích trước khi phát token mới. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update OneTimeToken t
           set t.consumedAt = :now
         where t.userId = :userId and t.purpose = :purpose and t.consumedAt is null
        """)
    int invalidateActive(
        @Param("userId") UUID userId,
        @Param("purpose") OneTimeToken.Purpose purpose,
        @Param("now") Instant now
    );
}
