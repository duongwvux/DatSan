package vn.datsan.backend.user.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import vn.datsan.backend.user.entity.Role;
import vn.datsan.backend.user.entity.User;
import vn.datsan.backend.user.entity.UserStatus;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByNormalizedEmail(String normalizedEmail);

    boolean existsByNormalizedEmail(String normalizedEmail);

    Optional<User> findByAccountCode(String accountCode);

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
