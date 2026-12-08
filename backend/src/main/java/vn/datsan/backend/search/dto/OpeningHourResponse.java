package vn.datsan.backend.search.dto;

/**
 * Giờ mở cửa của sân con theo thứ.
 *
 * @param dayOfWeek 1 = Thứ Hai … 7 = Chủ nhật
 * @param openTime  dạng {@code HH:mm}
 * @param closeTime dạng {@code HH:mm}
 */
public record OpeningHourResponse(int dayOfWeek, String openTime, String closeTime, boolean closed) {
}
