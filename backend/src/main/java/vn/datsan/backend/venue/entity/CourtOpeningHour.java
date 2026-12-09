package vn.datsan.backend.venue.entity;

import java.time.LocalTime;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "court_opening_hours")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CourtOpeningHour {

    @Id
    private UUID id;

    @Column(name = "court_id", nullable = false)
    private UUID courtId;

    @Column(nullable = false)
    private short weekday;

    @Column(name = "opens_at", nullable = false)
    private LocalTime opensAt;

    @Column(name = "closes_at", nullable = false)
    private LocalTime closesAt;

    @Column(name = "is_closed", nullable = false)
    private boolean closed;

    public CourtOpeningHour(UUID courtId, short weekday, LocalTime opensAt, LocalTime closesAt, boolean closed) {
        this.id = UUID.randomUUID();
        this.courtId = Objects.requireNonNull(courtId);
        this.weekday = weekday;
        this.opensAt = Objects.requireNonNull(opensAt);
        this.closesAt = Objects.requireNonNull(closesAt);
        this.closed = closed;
    }

    public void update(LocalTime opensAt, LocalTime closesAt, boolean closed) {
        this.opensAt = Objects.requireNonNull(opensAt);
        this.closesAt = Objects.requireNonNull(closesAt);
        this.closed = closed;
    }
}
