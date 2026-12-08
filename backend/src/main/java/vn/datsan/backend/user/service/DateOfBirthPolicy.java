package vn.datsan.backend.user.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Ngày sinh hợp lệ: từ năm 1900 và đủ 10 tuổi tính theo ngày ở Việt Nam,
 * cùng quy tắc với `dateOfBirthSchema` ở frontend.
 */
public final class DateOfBirthPolicy {
    public static final int MIN_AGE_YEARS = 10;

    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final LocalDate EARLIEST = LocalDate.of(1900, 1, 1);

    private DateOfBirthPolicy() {
    }

    public static boolean isValid(LocalDate dateOfBirth, Clock clock) {
        if (dateOfBirth == null) {
            return false;
        }

        LocalDate latest = LocalDate.ofInstant(clock.instant(), VIETNAM).minusYears(MIN_AGE_YEARS);

        return !dateOfBirth.isBefore(EARLIEST) && !dateOfBirth.isAfter(latest);
    }
}
