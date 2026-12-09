package vn.datsan.backend.venue.entity;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "court_price_rules")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CourtPriceRule {

    @Id
    private UUID id;

    @Column(name = "court_id", nullable = false)
    private UUID courtId;

    @Column(name = "weekday")
    private Short weekday;

    @Column(name = "from_time", nullable = false)
    private LocalTime fromTime;

    @Column(name = "to_time", nullable = false)
    private LocalTime toTime;

    @Column(name = "price_per_30min", nullable = false, precision = 18, scale = 2)
    private BigDecimal pricePer30Min;

    @Column(name = "valid_from")
    private LocalDate validFrom;

    @Column(name = "valid_until")
    private LocalDate validUntil;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PriceRuleKind kind;

    @Column(name = "holiday_date")
    private LocalDate holidayDate;

    @Column(name = "start_minute")
    private Integer startMinute;

    @Column(name = "end_minute")
    private Integer endMinute;

    @Column(name = "price_per_hour", precision = 18, scale = 2)
    private BigDecimal pricePerHour;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "court_price_rule_days", joinColumns = @JoinColumn(name = "rule_id"))
    @Column(name = "weekday", nullable = false)
    private Set<Integer> daysOfWeek = new LinkedHashSet<>();

    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    public CourtPriceRule(
            UUID courtId,
            PriceRuleKind kind,
            Collection<Integer> daysOfWeek,
            LocalDate holidayDate,
            int startMinute,
            int endMinute,
            long pricePerHour,
            Instant now
    ) {
        this.id = UUID.randomUUID();
        this.courtId = Objects.requireNonNull(courtId);
        this.active = true;
        this.createdAt = Objects.requireNonNull(now);
        update(kind, daysOfWeek, holidayDate, startMinute, endMinute, pricePerHour, now);
    }

    public void update(
            PriceRuleKind kind,
            Collection<Integer> daysOfWeek,
            LocalDate holidayDate,
            int startMinute,
            int endMinute,
            long pricePerHour,
            Instant now
    ) {
        this.kind = Objects.requireNonNull(kind);
        this.daysOfWeek.clear();
        if (kind == PriceRuleKind.WEEKDAY && daysOfWeek != null) {
            this.daysOfWeek.addAll(daysOfWeek);
        }
        this.weekday = (kind == PriceRuleKind.WEEKDAY && this.daysOfWeek.size() == 1)
                ? this.daysOfWeek.iterator().next().shortValue()
                : null;
        this.holidayDate = kind == PriceRuleKind.HOLIDAY ? holidayDate : null;
        this.validFrom = this.holidayDate;
        this.validUntil = this.holidayDate;
        this.startMinute = startMinute;
        this.endMinute = endMinute;
        this.fromTime = toLocalTime(startMinute, false);
        this.toTime = toLocalTime(endMinute, true);
        this.pricePerHour = BigDecimal.valueOf(pricePerHour);
        this.pricePer30Min = this.pricePerHour.divide(BigDecimal.TWO, 2, RoundingMode.HALF_UP);
        this.updatedAt = Objects.requireNonNull(now);
    }

    public Set<Integer> getDaysOfWeek() {
        return Collections.unmodifiableSet(daysOfWeek);
    }

    public int resolvedStartMinute() {
        return startMinute != null ? startMinute : fromTime.getHour() * 60 + fromTime.getMinute();
    }

    public int resolvedEndMinute() {
        if (endMinute != null) {
            return endMinute;
        }
        return toTime.equals(LocalTime.of(23, 59, 59)) ? 1440 : toTime.getHour() * 60 + toTime.getMinute();
    }

    public long pricePerHourVnd() {
        if (pricePerHour != null) {
            return pricePerHour.longValue();
        }
        return pricePer30Min.multiply(BigDecimal.TWO).longValue();
    }

    public boolean overlapsTime(int otherStartMinute, int otherEndMinute) {
        return resolvedStartMinute() < otherEndMinute && resolvedEndMinute() > otherStartMinute;
    }

    public boolean coversSegment(int segStartMinute, int segEndMinute) {
        return resolvedStartMinute() <= segStartMinute && resolvedEndMinute() >= segEndMinute;
    }

    private static LocalTime toLocalTime(int minute, boolean end) {
        if (end && minute >= 1440) {
            return LocalTime.of(23, 59, 59);
        }
        return LocalTime.of(minute / 60, minute % 60);
    }
}
