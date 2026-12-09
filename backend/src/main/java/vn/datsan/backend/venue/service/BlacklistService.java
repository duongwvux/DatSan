package vn.datsan.backend.venue.service;

import java.time.Clock;
import java.util.List;
import java.util.Map;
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
import vn.datsan.backend.user.entity.User;
import vn.datsan.backend.user.repository.UserRepository;
import vn.datsan.backend.user.service.UserAccountService;
import vn.datsan.backend.venue.dto.BlacklistEntryResponse;
import vn.datsan.backend.venue.dto.CreateBlacklistEntryRequest;
import vn.datsan.backend.venue.entity.BlacklistEntry;
import vn.datsan.backend.venue.entity.Venue;
import vn.datsan.backend.venue.repository.BlacklistEntryRepository;

/** UC-15: Danh sách đen theo địa điểm; thêm không hủy đơn đang có, gỡ là gỡ mềm. */
@Service
@RequiredArgsConstructor
public class BlacklistService {
    private final OwnerVenueService ownerVenues;
    private final BlacklistEntryRepository blacklist;
    private final UserAccountService userAccounts;
    private final UserRepository users;
    private final BookingRepository bookings;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PageResponse<BlacklistEntryResponse> list(UUID ownerAccountId, boolean includeRemoved, Pageable pageable) {
        Venue venue = ownerVenues.requireOwnedVenue(ownerAccountId);
        Page<BlacklistEntry> page = includeRemoved
                ? blacklist.findByVenueIdOrderByBlockedAtDesc(venue.getId(), pageable)
                : blacklist.findByVenueIdAndUnblockedAtIsNullOrderByBlockedAtDesc(venue.getId(), pageable);

        List<UUID> memberIds = page.getContent().stream().map(BlacklistEntry::getMemberAccountId).toList();
        Map<UUID, User> memberMap = memberIds.isEmpty()
                ? Map.of()
                : users.findAllById(memberIds).stream()
                        .collect(Collectors.toMap(User::getId, u -> u));

        return PageResponse.of(page, entry -> toResponse(entry, memberMap.get(entry.getMemberAccountId())));
    }

    @Transactional
    public BlacklistEntryResponse create(UUID ownerAccountId, CreateBlacklistEntryRequest request) {
        Venue venue = ownerVenues.requireOwnedVenue(ownerAccountId);

        User member = userAccounts.findByAccountCode(request.memberAccountCode())
                .orElseThrow(() -> new BusinessValidationException(List.of(
                        new FieldErrorResponse("memberAccountCode", "NOT_FOUND",
                                "Không tìm thấy thành viên có mã tài khoản này.")
                )));

        if (blacklist.existsByVenueIdAndMemberAccountIdAndUnblockedAtIsNull(venue.getId(), member.getId())) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "BLACKLIST_ENTRY_EXISTS",
                    "Thành viên đã ở trong danh sách đen."
            );
        }

        UUID relatedBookingId = request.relatedBookingId();
        String relatedBookingCode = request.relatedBookingCode() != null && !request.relatedBookingCode().isBlank()
                ? request.relatedBookingCode().trim().toUpperCase()
                : null;

        if (relatedBookingId != null && relatedBookingCode == null) {
            relatedBookingCode = bookings.findById(relatedBookingId).map(Booking::getBookingCode).orElse(null);
        }

        BlacklistEntry saved = blacklist.save(new BlacklistEntry(
                venue.getId(),
                member.getId(),
                relatedBookingId,
                relatedBookingCode,
                request.debtAmount(),
                request.reason().trim(),
                clock.instant()
        ));
        return toResponse(saved, member);
    }

    @Transactional
    public void remove(UUID ownerAccountId, UUID entryId) {
        Venue venue = ownerVenues.requireOwnedVenue(ownerAccountId);
        BlacklistEntry entry = blacklist.findByIdAndVenueId(entryId, venue.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy mục danh sách đen."));
        entry.remove(clock.instant());
    }

    @Transactional(readOnly = true)
    public boolean isMemberBlacklisted(UUID venueId, UUID memberAccountId) {
        return blacklist.existsByVenueIdAndMemberAccountIdAndUnblockedAtIsNull(venueId, memberAccountId);
    }

    private static BlacklistEntryResponse toResponse(BlacklistEntry entry, User member) {
        String fullName = member != null ? member.getFullName() : "";
        String accountCode = member != null && member.getAccountCode() != null ? member.getAccountCode() : "";
        return new BlacklistEntryResponse(
                entry.getId(),
                new BlacklistEntryResponse.MemberSummary(fullName, accountCode),
                entry.getRelatedBookingCode(),
                entry.debtAmountVnd(),
                entry.getReason(),
                entry.getBlockedAt(),
                entry.getUnblockedAt()
        );
    }
}
