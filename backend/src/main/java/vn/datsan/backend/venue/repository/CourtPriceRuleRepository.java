package vn.datsan.backend.venue.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import vn.datsan.backend.venue.entity.CourtPriceRule;

public interface CourtPriceRuleRepository extends JpaRepository<CourtPriceRule, UUID> {

    List<CourtPriceRule> findByCourtIdOrderByStartMinuteAsc(UUID courtId);

    Page<CourtPriceRule> findByCourtIdOrderByStartMinuteAsc(UUID courtId, Pageable pageable);
}
