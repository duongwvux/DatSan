package vn.datsan.backend.venue.dto;

import java.time.Instant;
import java.util.UUID;

import vn.datsan.backend.venue.entity.CourtBlock;

public record CourtBlockResponse(
        UUID id,
        UUID courtId,
        Instant startAt,
        Instant endAt,
        String reason
) {
    public static CourtBlockResponse from(CourtBlock block) {
        return new CourtBlockResponse(
                block.getId(),
                block.getCourtId(),
                block.getStartsAt(),
                block.getEndsAt(),
                block.getReason()
        );
    }
}
