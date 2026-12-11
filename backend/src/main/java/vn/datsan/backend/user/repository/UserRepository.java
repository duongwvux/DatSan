package vn.datsan.backend.user.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import vn.datsan.backend.user.entity.Role;
import vn.datsan.backend.user.entity.User;
import vn.datsan.backend.user.entity.UserStatus;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByNormalizedEmail(String normalizedEmail);

    boolean existsByNormalizedEmail(String normalizedEmail);

    Optional<User> findByAccountCode(String accountCode);

    boolean existsByPhone(String phone);

    boolean existsByPhoneAndIdNot(String phone, UUID id);

    /** Khóa dòng tài khoản để tuần tự hóa thao tác của cùng một người (ví dụ nộp hồ sơ chủ sân). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findForUpdateById(@Param("id") UUID id);

    @Query("""
        select u from User u
        where (:query is null or :query = ''
               or lower(u.fullName) like lower(concat('%', :query, '%'))
               or lower(u.email) like lower(concat('%', :query, '%'))
               or lower(coalesce(u.accountCode, '')) like lower(concat('%', :query, '%'))
               or lower(coalesce(u.phone, '')) like lower(concat('%', :query, '%')))
        """)
    Page<User> search(@Param("query") String query, Pageable pageable);

    @Query("select u.id from User u join u.roles r where r = :role and u.status = :status")
    List<UUID> findIdsByRoleAndStatus(Role role, UserStatus status);
}
