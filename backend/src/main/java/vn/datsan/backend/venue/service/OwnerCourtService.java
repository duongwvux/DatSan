package vn.datsan.backend.venue.service;

import java.time.Clock;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.common.exception.ApiException;
import vn.datsan.backend.common.exception.BusinessValidationException;
import vn.datsan.backend.common.exception.FieldErrorResponse;
import vn.datsan.backend.common.exception.ResourceNotFoundException;
import vn.datsan.backend.common.web.PageResponse;
import vn.datsan.backend.venue.dto.CourtOpeningHourDto;
import vn.datsan.backend.venue.dto.CourtResponse;
import vn.datsan.backend.venue.dto.CreateCourtRequest;
import vn.datsan.backend.venue.dto.SetOpeningHoursRequest;
import vn.datsan.backend.venue.dto.UpdateCourtRequest;
import vn.datsan.backend.venue.entity.Court;
import vn.datsan.backend.venue.entity.CourtOpeningHour;
import vn.datsan.backend.venue.entity.Sport;
import vn.datsan.backend.venue.entity.Venue;
import vn.datsan.backend.venue.repository.CourtOpeningHourRepository;
import vn.datsan.backend.venue.repository.CourtRepository;
import vn.datsan.backend.venue.repository.SportRepository;

/** UC-10 / UC-11: Quản lý sân con và giờ mở cửa theo thứ của chủ sân. */
@Service
@RequiredArgsConstructor
public class OwnerCourtService {
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");
    private static final LocalTime DEFAULT_OPEN = LocalTime.of(6, 0);
    private static final LocalTime DEFAULT_CLOSE = LocalTime.of(22, 0);

    private final OwnerVenueService ownerVenues;
    private final CourtRepository courts;
    private final CourtOpeningHourRepository openingHours;
    private final SportRepository sports;
    private final Clock clock;

    @Transactional(readOnly = true)
    public Court requireOwnedCourt(UUID ownerAccountId, UUID courtId) {
        Venue venue = ownerVenues.requireOwnedVenue(ownerAccountId);
        return courts.findByIdAndVenueId(courtId, venue.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sân con."));
    }

    @Transactional(readOnly = true)
    public PageResponse<CourtResponse> list(UUID ownerAccountId, Pageable pageable) {
        Venue venue = ownerVenues.requireOwnedVenue(ownerAccountId);
        Page<Court> page = courts.findByVenueIdOrderByCourtNameAsc(venue.getId(), pageable);

        List<UUID> courtIds = page.getContent().stream().map(Court::getId).toList();
        Map<UUID, List<CourtOpeningHour>> hoursByCourt = courtIds.isEmpty()
                ? Map.of()
                : openingHours.findByCourtIdInOrderByWeekdayAsc(courtIds).stream()
                        .collect(Collectors.groupingBy(CourtOpeningHour::getCourtId));

        Map<UUID, String> sportNames = sports.findAllById(
                page.getContent().stream().map(Court::getSportId).collect(Collectors.toSet())
        ).stream().collect(Collectors.toMap(Sport::getId, Sport::getName));

        return PageResponse.of(page, court -> toResponse(
                court,
                sportNames.getOrDefault(court.getSportId(), ""),
                hoursByCourt.getOrDefault(court.getId(), List.of())
        ));
    }

    @Transactional
    public CourtResponse create(UUID ownerAccountId, CreateCourtRequest request) {
        Venue venue = ownerVenues.requireOwnedVenue(ownerAccountId);
        String name = request.name().trim();

        Sport sport = sports.findById(request.sportId())
                .orElseThrow(() -> new BusinessValidationException(List.of(
                        new FieldErrorResponse("sportId", "RESOURCE_NOT_FOUND", "Môn thể thao không tồn tại.")
                )));

        if (courts.existsByVenueIdAndCourtNameIgnoreCase(venue.getId(), name)) {
            throw new ApiException(HttpStatus.CONFLICT, "COURT_NAME_EXISTS", "Tên sân con đã tồn tại trong địa điểm.");
        }

        Court court = courts.save(new Court(venue.getId(), sport.getId(), name, null, clock.instant()));

        List<CourtOpeningHour> defaultHours = java.util.stream.IntStream.rangeClosed(1, 7)
                .mapToObj(day -> openingHours.save(
                        new CourtOpeningHour(court.getId(), (short) day, DEFAULT_OPEN, DEFAULT_CLOSE, false)
                ))
                .toList();

        return toResponse(court, sport.getName(), defaultHours);
    }

    @Transactional
    public CourtResponse update(UUID ownerAccountId, UUID courtId, UpdateCourtRequest request) {
        Court court = requireOwnedCourt(ownerAccountId, courtId);
        String nextName = request.name() != null ? request.name().trim() : null;

        if (nextName != null && courts.existsByVenueIdAndCourtNameIgnoreCaseAndIdNot(
                court.getVenueId(), nextName, court.getId())) {
            throw new ApiException(HttpStatus.CONFLICT, "COURT_NAME_EXISTS", "Tên sân con đã tồn tại trong địa điểm.");
        }

        UUID nextSportId = request.sportId();
        if (nextSportId != null && !sports.existsById(nextSportId)) {
            throw new BusinessValidationException(List.of(
                    new FieldErrorResponse("sportId", "RESOURCE_NOT_FOUND", "Môn thể thao không tồn tại.")
            ));
        }

        court.update(nextName, nextSportId, request.hidden());
        String sportName = sports.findById(court.getSportId()).map(Sport::getName).orElse("");
        return toResponse(court, sportName, openingHours.findByCourtIdOrderByWeekdayAsc(court.getId()));
    }

    @Transactional
    public CourtResponse setOpeningHours(UUID ownerAccountId, UUID courtId, SetOpeningHoursRequest request) {
        Court court = requireOwnedCourt(ownerAccountId, courtId);

        Set<Integer> seenDays = new HashSet<>();
        for (CourtOpeningHourDto dto : request.openingHours()) {
            if (!seenDays.add(dto.dayOfWeek())) {
                throw new BusinessValidationException(List.of(
                        new FieldErrorResponse("openingHours", "DUPLICATE_WEEKDAY", "Trùng thứ trong tuần.")
                ));
            }
            LocalTime open = LocalTime.parse(dto.openTime());
            LocalTime close = LocalTime.parse(dto.closeTime());
            if (!dto.closed() && !open.isBefore(close)) {
                throw new BusinessValidationException(List.of(
                        new FieldErrorResponse("openingHours", "INVALID_RANGE", "Giờ mở cửa phải trước giờ đóng cửa.")
                ));
            }
        }

        openingHours.deleteByCourtId(court.getId());
        openingHours.flush();

        List<CourtOpeningHour> saved = request.openingHours().stream()
                .map(dto -> openingHours.save(new CourtOpeningHour(
                        court.getId(),
                        (short) dto.dayOfWeek(),
                        LocalTime.parse(dto.openTime()),
                        LocalTime.parse(dto.closeTime()),
                        dto.closed()
                )))
                .sorted(java.util.Comparator.comparingInt(CourtOpeningHour::getWeekday))
                .toList();

        String sportName = sports.findById(court.getSportId()).map(Sport::getName).orElse("");
        return toResponse(court, sportName, saved);
    }

    private static CourtResponse toResponse(Court court, String sportName, List<CourtOpeningHour> hours) {
        List<CourtOpeningHourDto> hourDtos = hours.stream()
                .map(h -> new CourtOpeningHourDto(
                        h.getWeekday(),
                        h.getOpensAt().format(HH_MM),
                        h.getClosesAt().format(HH_MM),
                        h.isClosed()
                ))
                .toList();
        return new CourtResponse(
                court.getId(),
                court.getVenueId(),
                court.getCourtName(),
                court.getSportId(),
                sportName,
                court.isHidden(),
                hourDtos
        );
    }
}
