package vn.datsan.backend.venue.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.booking.entity.Booking;
import vn.datsan.backend.booking.repository.BookingRepository;
import vn.datsan.backend.common.exception.ApiException;
import vn.datsan.backend.common.exception.BusinessValidationException;
import vn.datsan.backend.common.exception.FieldErrorResponse;
import vn.datsan.backend.common.exception.ResourceNotFoundException;
import vn.datsan.backend.common.web.PageResponse;
import vn.datsan.backend.venue.dto.CourtBlockResponse;
import vn.datsan.backend.venue.dto.CreateBlockRequest;
import vn.datsan.backend.venue.entity.Court;
import vn.datsan.backend.venue.entity.CourtBlock;
import vn.datsan.backend.venue.repository.CourtBlockRepository;

/** UC-11: Khóa lịch bảo trì/sự cố; cấm khóa đè lên đơn đang chiếm lịch. */
@Service
@RequiredArgsConstructor
public class CourtBlockService {
    private static final Duration RECENT_LOOKBACK = Duration.ofDays(1);

    private final OwnerCourtService ownerCourts;
    private final CourtBlockRepository blocks;
    private final BookingRepository bookings;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PageResponse<CourtBlockResponse> list(UUID ownerAccountId, UUID courtId, Pageable pageable) {
        ownerCourts.requireOwnedCourt(ownerAccountId, courtId);
        Instant threshold = clock.instant().minus(RECENT_LOOKBACK);
        Page<CourtBlock> page = blocks.findByCourtIdAndEndsAtAfterOrderByStartsAtAsc(courtId, threshold, pageable);
        return PageResponse.of(page, CourtBlockResponse::from);
    }

    @Transactional
    public CourtBlockResponse create(UUID ownerAccountId, UUID courtId, CreateBlockRequest request) {
        Court court = ownerCourts.requireOwnedCourt(ownerAccountId, courtId);

        if (!request.endAt().isAfter(request.startAt())) {
            throw new BusinessValidationException(List.of(
                    new FieldErrorResponse("endAt", "INVALID_RANGE", "Thời điểm kết thúc phải sau thời điểm bắt đầu.")
            ));
        }

        List<Booking> conflicts = bookings.findOccupyingBookings(
                court.getId(),
                request.startAt(),
                request.endAt()
        );
        if (!conflicts.isEmpty()) {
            String codes = conflicts.stream()
                    .map(Booking::getBookingCode)
                    .collect(Collectors.joining(", "));
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "BLOCK_CONFLICTS_BOOKING",
                    "Khoảng khóa trùng " + conflicts.size() + " đơn đang chiếm lịch (" + codes + ")."
            );
        }

        CourtBlock saved = blocks.save(new CourtBlock(
                court.getId(),
                request.startAt(),
                request.endAt(),
                request.reason().trim(),
                ownerAccountId
        ));
        return CourtBlockResponse.from(saved);
    }

    @Transactional
    public void delete(UUID ownerAccountId, UUID blockId) {
        CourtBlock block = blocks.findById(blockId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khoảng khóa lịch."));
        ownerCourts.requireOwnedCourt(ownerAccountId, block.getCourtId());
        blocks.delete(block);
    }
}
