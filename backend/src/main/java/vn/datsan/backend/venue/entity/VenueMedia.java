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
@Table(name = "venue_media")
@IdClass(VenueMedia.Key.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class VenueMedia {

    @Id
    @Column(name = "venue_id", nullable = false)
    private UUID venueId;

    @Id
    @Column(name = "file_id", nullable = false)
    private UUID fileId;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    public VenueMedia(UUID venueId, UUID fileId, int displayOrder) {
        this.venueId = Objects.requireNonNull(venueId);
        this.fileId = Objects.requireNonNull(fileId);
        this.displayOrder = displayOrder;
    }

    @NoArgsConstructor
    @EqualsAndHashCode
    public static class Key implements Serializable {
        private UUID venueId;
        private UUID fileId;

        public Key(UUID venueId, UUID fileId) {
            this.venueId = venueId;
            this.fileId = fileId;
        }
    }
}
