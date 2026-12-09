package vn.datsan.backend.venue.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "courts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Court {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID venueId;

    @Column(nullable = false)
    private UUID sportId;

    @Column(nullable = false, length = 150)
    private String courtName;

    @Column(columnDefinition = "text")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CourtStatus status;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    public Court(UUID venueId, UUID sportId, String courtName, String description, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.venueId = venueId;
        this.sportId = sportId;
        this.courtName = courtName;
        this.description = description;
        this.status = CourtStatus.ACTIVE;
        this.createdAt = createdAt;
    }

    public boolean isHidden() {
        return status == CourtStatus.HIDDEN;
    }

    public void update(String courtName, UUID sportId, Boolean hidden) {
        if (courtName != null) {
            this.courtName = courtName;
        }
        if (sportId != null) {
            this.sportId = sportId;
        }
        if (hidden != null) {
            this.status = hidden ? CourtStatus.HIDDEN : CourtStatus.ACTIVE;
        }
    }
}
