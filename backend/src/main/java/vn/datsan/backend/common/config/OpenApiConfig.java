package vn.datsan.backend.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

/**
 * Đặc tả OpenAPI sinh từ controller: {@code /v3/api-docs}, giao diện {@code /swagger-ui.html}.
 * Bấm "Authorize" và dán access token (lấy từ POST /api/v1/auth/login) để gọi API cần đăng nhập.
 */
@Configuration
public class OpenApiConfig {
    private static final String BEARER = "bearerAuth";

    @Bean
    OpenAPI datSanOpenApi() {
        return new OpenAPI()
            .info(new Info()
                .title("DatSan API")
                .version("v1")
                .description("API website đặt sân thể thao. Quy ước chung: docs/use-case-api.md."))
            .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                .type(SecurityScheme.Type.HTTP)
                .scheme("bearer")
                .bearerFormat("JWT")))
            .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }
}
