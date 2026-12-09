package vn.datsan.backend.venue.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import vn.datsan.backend.venue.entity.Amenity;

public interface AmenityRepository extends JpaRepository<Amenity, UUID> {

    Optional<Amenity> findByNameIgnoreCase(String name);
}
