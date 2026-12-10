package vn.datsan.backend.user.service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.common.exception.ApiException;
import vn.datsan.backend.common.exception.BusinessValidationException;
import vn.datsan.backend.common.exception.FieldErrorResponse;
import vn.datsan.backend.user.dto.UpdateProfileRequest;
import vn.datsan.backend.user.entity.FilePurpose;
import vn.datsan.backend.user.entity.StoredFile;
import vn.datsan.backend.user.entity.User;
import vn.datsan.backend.user.repository.UserRepository;

/** UC-03: người dùng sửa hồ sơ của mình (PATCH /users/me). */
@Service
@RequiredArgsConstructor
public class UserProfileService {
    private final UserRepository users;
    private final UploadService uploads;
    private final Clock clock;

    @Transactional
    public User update(UUID userId, UpdateProfileRequest request) {
        User user = users.findById(userId).orElseThrow(UserProfileService::invalidSession);
        List<FieldErrorResponse> errors = new ArrayList<>();

        String fullName = user.getFullName();
        if (request.fullName() != null) {
            fullName = request.fullName().strip();
            if (fullName.length() < 2) {
                errors.add(new FieldErrorResponse("fullName", "INVALID_SIZE", "Họ tên tối thiểu 2 ký tự."));
            }
        }

        String phone = user.getPhone();
        if (request.phone() != null) {
            Optional<String> normalized = PhoneNormalizer.normalize(request.phone());
            if (normalized.isEmpty()) {
                errors.add(new FieldErrorResponse("phone", "INVALID_FORMAT", "Số điện thoại không hợp lệ."));
            } else {
                phone = normalized.get();
            }
        }

        if (request.dateOfBirth() != null && !DateOfBirthPolicy.isValid(request.dateOfBirth(), clock)) {
            errors.add(new FieldErrorResponse(
                "dateOfBirth",
                "INVALID_DATE",
                "Ngày sinh không hợp lệ (phải đủ %d tuổi).".formatted(DateOfBirthPolicy.MIN_AGE_YEARS)
            ));
        }

        if (!errors.isEmpty()) {
            throw new BusinessValidationException(errors);
        }

        if (phone != null && !phone.equals(user.getPhone()) && users.existsByPhoneAndIdNot(phone, userId)) {
            throw UserAccountService.phoneAlreadyExists();
        }

        Instant now = clock.instant();
        user.changeContact(fullName, phone, now);

        String contactAddress = user.getContactAddress();
        if (request.contactAddress() != null) {
            contactAddress = request.contactAddress().isBlank() ? null : request.contactAddress().strip();
        }
        user.changePersonalInfo(
            request.gender() != null ? request.gender() : user.getGender(),
            request.dateOfBirth() != null ? request.dateOfBirth() : user.getDateOfBirth(),
            contactAddress,
            now
        );

        if (request.avatarUploadId() != null) {
            StoredFile avatar = uploads.requireOwnUpload(
                userId, request.avatarUploadId(), FilePurpose.AVATAR, "avatarUploadId"
            );
            user.changeAvatarUrl(avatar.publicUrl(), now);
        }

        return user;
    }

    private static ApiException invalidSession() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_TOKEN", "Phiên đăng nhập không hợp lệ.");
    }
}
