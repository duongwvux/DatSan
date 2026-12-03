package vn.datsan.backend.common.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TimeConfig {

    /** Mọi service lấy thời gian qua Clock để test điều khiển được thời gian. */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
