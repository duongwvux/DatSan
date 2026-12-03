package vn.datsan.backend.auth.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import vn.datsan.backend.auth.service.AuthMailer;
import vn.datsan.backend.auth.service.LoggingAuthMailer;

@Configuration
@EnableConfigurationProperties(AuthProperties.class)
public class AuthConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Bản ghi log, chỉ dùng khi chưa có bean gửi email thật của module notification. */
    @Bean
    @ConditionalOnMissingBean(AuthMailer.class)
    AuthMailer loggingAuthMailer() {
        return new LoggingAuthMailer();
    }
}
