package vn.datsan.backend.common.ratelimit;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Giới hạn tần suất theo IP, tiền tố {@code datsan.rate-limit}. Mỗi nhóm có một bucket
 * riêng cho từng IP, nạp lại đều trong một phút.
 */
@ConfigurationProperties("datsan.rate-limit")
public record RateLimitProperties(
    @DefaultValue("true") boolean enabled,
    @DefaultValue("20") int authPerMinute,
    @DefaultValue("30") int uploadPerMinute,
    @DefaultValue("300") int apiPerMinute
) {
}
