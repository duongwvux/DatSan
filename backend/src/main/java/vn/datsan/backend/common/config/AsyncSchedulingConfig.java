package vn.datsan.backend.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Bật {@code @Scheduled} cho tác vụ nền (A1–A6) và {@code @Async} cho việc gửi email.
 * Từng tác vụ tắt được bằng {@code datsan.jobs.enabled=false} (test đặt sẵn).
 */
@Configuration
@EnableAsync
@EnableScheduling
public class AsyncSchedulingConfig {
}
