package vn.datsan.backend.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import vn.datsan.backend.auth.service.AuthMailer;

@TestConfiguration
public class AuthTestConfig {

    /** Đồng hồ thật cộng thêm một độ lệch điều khiển được, để test các mốc hết hạn. */
    public static class MutableClock extends Clock {
        private volatile Duration offset = Duration.ZERO;

        public void advance(Duration duration) {
            offset = offset.plus(duration);
        }

        public void reset() {
            offset = Duration.ZERO;
        }

        @Override
        public Instant instant() {
            return Instant.now().plus(offset);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }

    /** Giữ lại link gần nhất gửi cho mỗi email thay vì gửi thư thật. */
    public static class CapturingMailer implements AuthMailer {
        private final Map<String, String> verificationLinks = new ConcurrentHashMap<>();
        private final Map<String, String> resetLinks = new ConcurrentHashMap<>();

        @Override
        public void sendEmailVerification(String email, String link) {
            verificationLinks.put(email, link);
        }

        @Override
        public void sendPasswordReset(String email, String link) {
            resetLinks.put(email, link);
        }

        public String verificationToken(String email) {
            return tokenOf(verificationLinks.get(email));
        }

        public String resetToken(String email) {
            return tokenOf(resetLinks.get(email));
        }

        private static String tokenOf(String link) {
            return link == null ? null : link.substring(link.indexOf("#token=") + 7);
        }
    }

    @Bean
    @Primary
    MutableClock testClock() {
        return new MutableClock();
    }

    @Bean
    @Primary
    CapturingMailer capturingMailer() {
        return new CapturingMailer();
    }
}
