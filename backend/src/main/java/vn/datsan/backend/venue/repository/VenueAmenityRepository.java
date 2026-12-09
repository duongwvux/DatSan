package vn.datsan.backend.venue.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import vn.datsan.backend.venue.entity.VenueAmenity;

public interface VenueAmenityRepository extends JpaRepository<VenueAmenity, VenueAmenity.Key> {

    @Query("""
        select a.name from VenueAmenity va
        join Amenity a on a.id = va.amenityId
        where va.venueId = :venueId
        order by va.displayOrder asc
        """)
    List<String> findAmenityNamesByVenueId(UUID venueId);

    void deleteByVenueId(UUID venueId);
}
