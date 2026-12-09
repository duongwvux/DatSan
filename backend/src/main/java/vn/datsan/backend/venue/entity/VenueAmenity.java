package vn.datsan.backend.venue.entity;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "venue_amenities")
@IdClass(VenueAmenity.Key.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class VenueAmenity {

    @Id
    @Column(name = "venue_id", nullable = false)
    private UUID venueId;

    @Id
    @Column(name = "amenity_id", nullable = false)
    private UUID amenityId;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    public VenueAmenity(UUID venueId, UUID amenityId, int displayOrder) {
        this.venueId = Objects.requireNonNull(venueId);
        this.amenityId = Objects.requireNonNull(amenityId);
        this.displayOrder = displayOrder;
    }

    @NoArgsConstructor
    @EqualsAndHashCode
    public static class Key implements Serializable {
        private UUID venueId;
        private UUID amenityId;

        public Key(UUID venueId, UUID amenityId) {
            this.venueId = venueId;
            this.amenityId = amenityId;
        }
    }
}
