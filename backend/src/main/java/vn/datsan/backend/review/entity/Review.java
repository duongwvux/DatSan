package vn.datsan.backend.review.entity;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "reviews")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Review {

    /** Q12: tác giả được sửa trong 7 × 24 giờ kể từ lúc tạo. */
    public static final Duration EDIT_WINDOW = Duration.ofDays(7);

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, updatable = false)
    private UUID bookingId;

    @Column(nullable = false, updatable = false)
    private UUID memberAccountId;

    @Column(nullable = false)
    private short rating;

    @Column(name = "comment", nullable = false, columnDefinition = "text")
    private String content;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant updatedAt;

    public Review(UUID bookingId, UUID memberAccountId, int rating, String content, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.bookingId = bookingId;
        this.memberAccountId = memberAccountId;
        this.rating = (short) rating;
        this.content = content;
        this.createdAt = createdAt;
    }

    public Instant editableUntil() {
        return createdAt.plus(EDIT_WINDOW);
    }

    /** Hết hạn sửa đúng lúc {@link #editableUntil()}. */
    public boolean isEditableAt(Instant now) {
        return now.isBefore(editableUntil());
    }

    public void edit(Integer rating, String content, Instant now) {
        if (rating != null) {
            this.rating = rating.shortValue();
        }
        if (content != null) {
            this.content = content;
        }
        this.updatedAt = now;
    }
}
