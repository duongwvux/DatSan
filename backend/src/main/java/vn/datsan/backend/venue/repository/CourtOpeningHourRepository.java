package vn.datsan.backend.venue.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import vn.datsan.backend.venue.entity.CourtOpeningHour;

public interface CourtOpeningHourRepository extends JpaRepository<CourtOpeningHour, UUID> {

    List<CourtOpeningHour> findByCourtIdOrderByWeekdayAsc(UUID courtId);

    List<CourtOpeningHour> findByCourtIdInOrderByWeekdayAsc(Collection<UUID> courtIds);

    void deleteByCourtId(UUID courtId);
}
