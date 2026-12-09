package vn.datsan.backend.stats.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import vn.datsan.backend.stats.entity.CommissionStatement;

public interface CommissionStatementRepository extends JpaRepository<CommissionStatement, UUID> {

    Page<CommissionStatement> findByVenueIdOrderByPeriodMonthDesc(UUID venueId, Pageable pageable);

    Optional<CommissionStatement> findByIdAndVenueId(UUID id, UUID venueId);
}
