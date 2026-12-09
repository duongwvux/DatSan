package vn.datsan.backend.venue.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import vn.datsan.backend.venue.entity.Venue;

public interface VenueRepository extends JpaRepository<Venue, UUID> {

    Optional<Venue> findByOwnerAccountId(UUID ownerAccountId);

    boolean existsByOwnerAccountId(UUID ownerAccountId);
}
