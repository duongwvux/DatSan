package vn.datsan.backend.venue.repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import vn.datsan.backend.venue.entity.CourtBlock;

public interface CourtBlockRepository extends JpaRepository<CourtBlock, UUID> {

    Page<CourtBlock> findByCourtIdAndEndsAtAfterOrderByStartsAtAsc(
            UUID courtId,
            Instant threshold,
            Pageable pageable
    );

    Optional<CourtBlock> findByIdAndCourtId(UUID id, UUID courtId);
}
