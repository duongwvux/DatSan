package vn.datsan.backend.venue.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.datsan.backend.venue.entity.Court;

public interface CourtRepository extends JpaRepository<Court, UUID> {

    List<Court> findByVenueIdOrderByCourtNameAsc(UUID venueId);

    Page<Court> findByVenueIdOrderByCourtNameAsc(UUID venueId, Pageable pageable);

    Optional<Court> findByIdAndVenueId(UUID id, UUID venueId);

    boolean existsByVenueIdAndCourtNameIgnoreCase(UUID venueId, String courtName);

    boolean existsByVenueIdAndCourtNameIgnoreCaseAndIdNot(UUID venueId, String courtName, UUID id);
}
