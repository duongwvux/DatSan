package vn.datsan.backend.notification.service;

import java.text.NumberFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Định dạng tiền và giờ trong nội dung thông báo/email, theo giờ Việt Nam. */
public final class MessageFormats {
    public static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm").withZone(VIETNAM);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(VIETNAM);

    private MessageFormats() {
    }

    /** 120000 → "120.000 ₫". */
    public static String vnd(long amount) {
        return NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN")).format(amount) + " ₫";
    }

    /** "18:30 05/12/2026". */
    public static String dateTime(Instant instant) {
        return TIME.format(instant) + " " + DATE.format(instant);
    }

    /** "18:00–19:00 ngày 05/12/2026". */
    public static String slot(Instant start, Instant end) {
        return TIME.format(start) + "–" + TIME.format(end) + " ngày " + DATE.format(start);
    }
}
