package vn.datsan.backend.offer.repository;

import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import vn.datsan.backend.offer.entity.ContentStatus;
import vn.datsan.backend.offer.entity.DiscountCode;

public interface DiscountCodeRepository extends JpaRepository<DiscountCode, UUID> {

    Page<DiscountCode> findByVenueId(UUID venueId, Pageable pageable);

    Page<DiscountCode> findByStatus(ContentStatus status, Pageable pageable);

    boolean existsByCode(String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from DiscountCode d where d.id = :id")
    Optional<DiscountCode> findForUpdateById(@Param("id") UUID id);
}
