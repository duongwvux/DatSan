package vn.datsan.backend.venue.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import vn.datsan.backend.venue.entity.VenueMedia;

public interface VenueMediaRepository extends JpaRepository<VenueMedia, VenueMedia.Key> {

    List<VenueMedia> findByVenueIdOrderByDisplayOrderAsc(UUID venueId);

    void deleteByVenueId(UUID venueId);
}
