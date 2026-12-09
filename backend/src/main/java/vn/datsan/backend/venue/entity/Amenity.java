package vn.datsan.backend.venue.entity;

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
@Table(name = "amenities")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Amenity {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 120)
    private String name;

    public Amenity(String name) {
        this.id = UUID.randomUUID();
        this.name = Objects.requireNonNull(name);
    }
}
