package vn.datsan.backend.venue.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import vn.datsan.backend.venue.entity.BlacklistEntry;

public interface BlacklistEntryRepository extends JpaRepository<BlacklistEntry, UUID> {

    Page<BlacklistEntry> findByVenueIdOrderByBlockedAtDesc(UUID venueId, Pageable pageable);

    Page<BlacklistEntry> findByVenueIdAndUnblockedAtIsNullOrderByBlockedAtDesc(UUID venueId, Pageable pageable);

    Optional<BlacklistEntry> findByIdAndVenueId(UUID id, UUID venueId);

    boolean existsByVenueIdAndMemberAccountIdAndUnblockedAtIsNull(UUID venueId, UUID memberAccountId);
}
