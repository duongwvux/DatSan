package vn.datsan.backend.common;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
    "datsan.rate-limit.enabled=true",
    "datsan.rate-limit.auth-per-minute=3",
    "datsan.rate-limit.api-per-minute=5"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RateLimitFilterTest {
    private static final String ORIGIN = "http://localhost:5173";

    @Autowired MockMvc mvc;

    @Test
    void loginIsLimitedPerIpWithRetryAfter() throws Exception {
        for (int i = 0; i < 3; i++) {
            mvc.perform(login("10.0.0.1")).andExpect(status().isUnauthorized());
        }

        mvc.perform(login("10.0.0.1"))
            .andExpect(status().isTooManyRequests())
            .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
            .andExpect(jsonPath("$.traceId").isNotEmpty())
            .andExpect(header().exists("Retry-After"));

        // IP khác có bucket riêng.
        mvc.perform(login("10.0.0.2")).andExpect(status().isUnauthorized());
    }

    @Test
    void otherApisShareTheGeneralLimitButVnpayCallbacksAreExempt() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(get("/api/v1/sports").with(ip("10.0.1.1"))).andExpect(status().isOk());
        }
        mvc.perform(get("/api/v1/sports").with(ip("10.0.1.1"))).andExpect(status().isTooManyRequests());

        for (int i = 0; i < 7; i++) {
            mvc.perform(get("/api/v1/payments/vnpay/ipn").with(ip("10.0.2.1")))
                .andExpect(result -> org.assertj.core.api.Assertions
                    .assertThat(result.getResponse().getStatus()).isNotEqualTo(429));
        }
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor ip(String address) {
        return request -> {
            request.setRemoteAddr(address);
            return request;
        };
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder login(String address) {
        return post("/api/v1/auth/login")
            .with(ip(address))
            .header("Origin", ORIGIN)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"email\":\"khong-ton-tai@example.com\",\"password\":\"sai-mat-khau-123\"}");
    }
}
