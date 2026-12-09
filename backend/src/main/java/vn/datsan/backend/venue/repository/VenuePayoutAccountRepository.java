package vn.datsan.backend.venue.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import vn.datsan.backend.venue.entity.VenuePayoutAccount;

public interface VenuePayoutAccountRepository extends JpaRepository<VenuePayoutAccount, UUID> {

    Optional<VenuePayoutAccount> findFirstByVenueIdAndActiveTrueOrderByCreatedAtDesc(UUID venueId);

    List<VenuePayoutAccount> findByVenueIdAndActiveTrue(UUID venueId);
}
