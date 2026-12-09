package vn.datsan.backend.venue.entity;

import java.time.Instant;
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
@Table(name = "court_blocks")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CourtBlock {

    @Id
    private UUID id;

    @Column(name = "court_id", nullable = false)
    private UUID courtId;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;

    @Column(columnDefinition = "text")
    private String reason;

    @Column(name = "created_by_account_id", nullable = false)
    private UUID createdByAccountId;

    public CourtBlock(UUID courtId, Instant startsAt, Instant endsAt, String reason, UUID createdByAccountId) {
        this.id = UUID.randomUUID();
        this.courtId = Objects.requireNonNull(courtId);
        this.startsAt = Objects.requireNonNull(startsAt);
        this.endsAt = Objects.requireNonNull(endsAt);
        this.reason = reason;
        this.createdByAccountId = Objects.requireNonNull(createdByAccountId);
    }
}
