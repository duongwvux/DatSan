package vn.datsan.backend.venue.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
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
@Table(name = "venues")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Venue {

    @Id
    private UUID id;

    @Column(name = "owner_account_id", nullable = false, unique = true)
    private UUID ownerAccountId;

    @Column(name = "approved_application_id", unique = true)
    private UUID approvedApplicationId;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(nullable = false, columnDefinition = "text")
    private String address;

    @Column(length = 100)
    private String district;

    @Column(precision = 10, scale = 7)
    private BigDecimal latitude;

    @Column(precision = 10, scale = 7)
    private BigDecimal longitude;

    @Column(name = "contact_phone", length = 25)
    private String contactPhone;

    @Column(name = "area_m2", precision = 12, scale = 2)
    private BigDecimal areaM2;

    @Column(columnDefinition = "text")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private VenueStatus status;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    public Venue(
            UUID ownerAccountId,
            UUID approvedApplicationId,
            String name,
            String address,
            String district,
            BigDecimal latitude,
            BigDecimal longitude,
            String contactPhone,
            BigDecimal areaM2,
            String description,
            Instant createdAt
    ) {
        this.id = UUID.randomUUID();
        this.ownerAccountId = Objects.requireNonNull(ownerAccountId);
        this.approvedApplicationId = approvedApplicationId;
        this.name = Objects.requireNonNull(name);
        this.address = Objects.requireNonNull(address);
        this.district = district;
        this.latitude = latitude;
        this.longitude = longitude;
        this.contactPhone = contactPhone;
        this.areaM2 = areaM2;
        this.description = description;
        this.status = VenueStatus.ACTIVE;
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    public void updateInfo(
            String name,
            String address,
            String district,
            String description,
            BigDecimal latitude,
            BigDecimal longitude
    ) {
        if (name != null) {
            this.name = name;
        }
        if (address != null) {
            this.address = address;
        }
        if (district != null) {
            this.district = district;
        }
        if (description != null) {
            this.description = description;
        }
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public void changeStatus(VenueStatus status) {
        this.status = Objects.requireNonNull(status);
    }
}
