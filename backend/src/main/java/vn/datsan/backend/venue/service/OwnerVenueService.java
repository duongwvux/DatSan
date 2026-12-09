package vn.datsan.backend.venue.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.common.exception.BusinessValidationException;
import vn.datsan.backend.common.exception.FieldErrorResponse;
import vn.datsan.backend.common.exception.ResourceNotFoundException;
import vn.datsan.backend.user.entity.StoredFile;
import vn.datsan.backend.user.repository.StoredFileRepository;
import vn.datsan.backend.venue.dto.GeoPointDto;
import vn.datsan.backend.venue.dto.OwnerVenueResponse;
import vn.datsan.backend.venue.dto.UpdateOwnerVenueRequest;
import vn.datsan.backend.venue.dto.UpdatePayoutAccountRequest;
import vn.datsan.backend.venue.entity.Amenity;
import vn.datsan.backend.venue.entity.Venue;
import vn.datsan.backend.venue.entity.VenueAmenity;
import vn.datsan.backend.venue.entity.VenueMedia;
import vn.datsan.backend.venue.entity.VenuePayoutAccount;
import vn.datsan.backend.venue.repository.AmenityRepository;
import vn.datsan.backend.venue.repository.VenueAmenityRepository;
import vn.datsan.backend.venue.repository.VenueMediaRepository;
import vn.datsan.backend.venue.repository.VenuePayoutAccountRepository;
import vn.datsan.backend.venue.repository.VenueRepository;

/** UC-10: Quản lý địa điểm và tài khoản nhận tiền của chủ sân (tối đa 1 địa điểm/Owner). */
@Service
@RequiredArgsConstructor
public class OwnerVenueService {
    private static final String DEFAULT_BANK_BIN = "970422";
    private static final Map<String, String> BANK_BINS = Map.of(
            "MB BANK", "970422",
            "MBBANK", "970422",
            "MB", "970422",
            "VIETCOMBANK", "970436",
            "VCB", "970436",
            "TECHCOMBANK", "970407",
            "TCB", "970407",
            "BIDV", "970418",
            "VIETINBANK", "970415",
            "ACB", "970416"
    );

    private final VenueRepository venues;
    private final VenuePayoutAccountRepository payoutAccounts;
    private final AmenityRepository amenities;
    private final VenueAmenityRepository venueAmenities;
    private final VenueMediaRepository venueMedia;
    private final StoredFileRepository files;
    private final Clock clock;

    @Transactional(readOnly = true)
    public Venue requireOwnedVenue(UUID ownerAccountId) {
        return venues.findByOwnerAccountId(ownerAccountId)
                .orElseThrow(() -> new ResourceNotFoundException("Bạn chưa có địa điểm."));
    }

    @Transactional(readOnly = true)
    public OwnerVenueResponse getMyVenue(UUID ownerAccountId) {
        return toResponse(requireOwnedVenue(ownerAccountId));
    }

    @Transactional
    public OwnerVenueResponse updateMyVenue(UUID ownerAccountId, UpdateOwnerVenueRequest request) {
        Venue venue = requireOwnedVenue(ownerAccountId);

        BigDecimal lat = request.location() != null ? request.location().lat() : venue.getLatitude();
        BigDecimal lng = request.location() != null ? request.location().lng() : venue.getLongitude();

        venue.updateInfo(
                trimOrNull(request.name()),
                trimOrNull(request.address()),
                trimOrNull(request.district()),
                request.description() != null ? request.description().trim() : null,
                lat,
                lng
        );

        if (request.amenities() != null) {
            replaceAmenities(venue.getId(), request.amenities());
        }

        if (request.imageUploadIds() != null) {
            replaceMedia(venue.getId(), request.imageUploadIds());
        }

        return toResponse(venue);
    }

    @Transactional
    public OwnerVenueResponse setPayoutAccount(UUID ownerAccountId, UpdatePayoutAccountRequest request) {
        Venue venue = requireOwnedVenue(ownerAccountId);
        Instant now = clock.instant();

        payoutAccounts.findByVenueIdAndActiveTrue(venue.getId())
                .forEach(VenuePayoutAccount::deactivate);

        String bankName = request.bankName().trim();
        String bankBin = request.bankBin() != null && !request.bankBin().isBlank()
                ? request.bankBin().trim()
                : inferBankBin(bankName);

        payoutAccounts.save(new VenuePayoutAccount(
                venue.getId(),
                bankBin,
                bankName,
                request.accountHolder().trim().toUpperCase(Locale.ROOT),
                request.accountNumber().trim(),
                now
        ));

        return toResponse(venue);
    }

    /** Tạo địa điểm và tài khoản nhận tiền trong cùng transaction khi Admin duyệt hồ sơ Owner (UC-17). */
    @Transactional
    public Venue createFromApprovedApplication(
            UUID ownerAccountId,
            UUID applicationId,
            String venueName,
            String venueAddress,
            String contactPhone,
            BigDecimal areaM2,
            String description,
            String bankBin,
            String bankName,
            String bankAccountHolder,
            String bankAccountNumber
    ) {
        Instant now = clock.instant();
        Venue venue = venues.save(new Venue(
                ownerAccountId,
                applicationId,
                venueName.trim(),
                venueAddress.trim(),
                null,
                null,
                null,
                contactPhone,
                areaM2,
                description,
                now
        ));

        payoutAccounts.save(new VenuePayoutAccount(
                venue.getId(),
                bankBin != null && !bankBin.isBlank() ? bankBin : inferBankBin(bankName),
                bankName.trim(),
                bankAccountHolder.trim().toUpperCase(Locale.ROOT),
                bankAccountNumber.trim(),
                now
        ));

        return venue;
    }

    private void replaceAmenities(UUID venueId, List<String> names) {
        venueAmenities.deleteByVenueId(venueId);
        venueAmenities.flush();

        LinkedHashSet<String> uniqueNames = new LinkedHashSet<>();
        for (String raw : names) {
            if (raw != null && !raw.isBlank()) {
                uniqueNames.add(raw.trim());
            }
        }

        int order = 0;
        for (String name : uniqueNames) {
            Amenity amenity = amenities.findByNameIgnoreCase(name)
                    .orElseGet(() -> amenities.save(new Amenity(name)));
            venueAmenities.save(new VenueAmenity(venueId, amenity.getId(), order++));
        }
    }

    private void replaceMedia(UUID venueId, List<UUID> fileIds) {
        venueMedia.deleteByVenueId(venueId);
        venueMedia.flush();

        LinkedHashSet<UUID> uniqueIds = new LinkedHashSet<>(fileIds);
        int order = 0;
        for (UUID fileId : uniqueIds) {
            if (!files.existsById(fileId)) {
                throw new BusinessValidationException(List.of(
                        new FieldErrorResponse("imageUploadIds", "RESOURCE_NOT_FOUND", "Không tìm thấy tệp ảnh.")
                ));
            }
            venueMedia.save(new VenueMedia(venueId, fileId, order++));
        }
    }

    private OwnerVenueResponse toResponse(Venue venue) {
        GeoPointDto location = venue.getLatitude() != null && venue.getLongitude() != null
                ? new GeoPointDto(venue.getLatitude(), venue.getLongitude())
                : null;

        List<String> amenityNames = venueAmenities.findAmenityNamesByVenueId(venue.getId());

        List<VenueMedia> mediaList = venueMedia.findByVenueIdOrderByDisplayOrderAsc(venue.getId());
        List<UUID> fileIds = mediaList.stream().map(VenueMedia::getFileId).toList();
        Map<UUID, StoredFile> fileMap = files.findAllById(fileIds).stream()
                .collect(java.util.stream.Collectors.toMap(StoredFile::getId, f -> f));

        List<OwnerVenueResponse.ImageItem> images = mediaList.stream()
                .map(m -> {
                    StoredFile file = fileMap.get(m.getFileId());
                    String url = file != null ? file.getStorageKey() : "/api/v1/uploads/" + m.getFileId();
                    return new OwnerVenueResponse.ImageItem(m.getFileId(), url);
                })
                .toList();

        OwnerVenueResponse.PayoutAccountItem payoutItem = payoutAccounts
                .findFirstByVenueIdAndActiveTrueOrderByCreatedAtDesc(venue.getId())
                .map(account -> new OwnerVenueResponse.PayoutAccountItem(
                        account.getBankName(),
                        account.maskedAccountNumber(),
                        account.getAccountHolderName()
                ))
                .orElse(null);

        return new OwnerVenueResponse(
                venue.getId(),
                venue.getName(),
                venue.getAddress(),
                venue.getDistrict() != null ? venue.getDistrict() : "",
                venue.getDescription() != null ? venue.getDescription() : "",
                location,
                amenityNames,
                images,
                payoutItem
        );
    }

    private static String inferBankBin(String bankName) {
        if (bankName == null) {
            return DEFAULT_BANK_BIN;
        }
        return BANK_BINS.getOrDefault(bankName.trim().toUpperCase(Locale.ROOT), DEFAULT_BANK_BIN);
    }

    private static String trimOrNull(String value) {
        return value == null ? null : value.trim();
    }
}
