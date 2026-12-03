package vn.datsan.backend.auth.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import vn.datsan.backend.auth.entity.LoginAttempt;

public interface LoginAttemptRepository extends JpaRepository<LoginAttempt, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from LoginAttempt a where a.normalizedEmail = :email")
    Optional<LoginAttempt> findForUpdate(@Param("email") String email);

    @Modifying
    @Query("delete from LoginAttempt a where a.normalizedEmail = :email")
    int deleteByEmail(@Param("email") String email);
}
