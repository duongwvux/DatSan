package vn.datsan.backend.auth.config;

import java.time.Duration;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestCustomizers;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestRedirectFilter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.session.NullAuthenticatedSessionStrategy;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.auth.oauth2.GoogleLoginFailureHandler;
import vn.datsan.backend.auth.oauth2.GoogleLoginSuccessHandler;
import vn.datsan.backend.auth.security.ApiAccessDeniedHandler;
import vn.datsan.backend.auth.security.ApiAuthenticationEntryPoint;
import vn.datsan.backend.auth.security.SessionJwtAuthenticationConverter;
import vn.datsan.backend.auth.web.CookieAuthEndpoints;
import vn.datsan.backend.auth.web.CookieAuthOriginFilter;
import vn.datsan.backend.common.exception.ErrorResponseWriter;

/**
 * API xác thực bằng Bearer JWT, không dùng HTTP session làm cách đăng nhập thứ hai.
 * Phân quyền theo vai trò dùng {@code @PreAuthorize("hasRole('OWNER')")} ở controller;
 * quyền sở hữu tài nguyên do từng module tự kiểm tra.
 */
@Configuration
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {
    private static final String AUTH_API = "/api/v1/auth/";
    /** IPN và Return URL của VNPAY: xác thực bằng chữ ký của VNPAY, không dùng JWT. */
    private static final String VNPAY_CALLBACKS = "/api/v1/payments/vnpay/";

    private final AuthProperties properties;
    private final SessionJwtAuthenticationConverter jwtAuthenticationConverter;
    private final ApiAuthenticationEntryPoint authenticationEntryPoint;
    private final ApiAccessDeniedHandler accessDeniedHandler;
    private final GoogleLoginSuccessHandler googleSuccessHandler;
    private final GoogleLoginFailureHandler googleFailureHandler;
    private final ErrorResponseWriter errorResponseWriter;

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            ObjectProvider<ClientRegistrationRepository> clientRegistrations
    ) throws Exception {
        http
            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable)
            .requestCache(AbstractHttpConfigurer::disable)
            // CSRF chỉ bắt buộc với các POST xác thực bằng cookie refresh.
            .csrf(csrf -> csrf
                .csrfTokenRepository(csrfTokenRepository())
                .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                .requireCsrfProtectionMatcher(CookieAuthEndpoints::matches)
                // Mặc định Spring xóa CSRF token mỗi khi xác thực thành công, tức mọi request
                // Bearer. API stateless nên không có phiên để chống fixation; giữ nguyên cookie
                // để lần refresh khi tải lại trang không phải gọi /auth/csrf.
                .sessionAuthenticationStrategy(new NullAuthenticatedSessionStrategy()))
            .addFilterBefore(
                new CookieAuthOriginFilter(properties.allowedOrigins(), errorResponseWriter),
                CsrfFilter.class
            )
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(org.springframework.http.HttpMethod.GET, "/ws").permitAll()
                .requestMatchers("/api/v1/auth/**").permitAll()
                .requestMatchers("/oauth2/**", "/login/oauth2/**").permitAll()
                .requestMatchers("/actuator/health", "/error").permitAll()
                .requestMatchers(HttpMethod.GET, VNPAY_CALLBACKS + "ipn", VNPAY_CALLBACKS + "return").permitAll()
                // Tra cứu sân và đánh giá (UC-01) công khai; lịch trống cần đăng nhập (Q09).
                .requestMatchers(HttpMethod.GET, "/api/v1/venues", "/api/v1/venues/*",
                    "/api/v1/venues/*/reviews", "/api/v1/sports").permitAll()
                // Trang Nổi bật: thông báo/khuyến mãi đã duyệt (UC-14/19).
                .requestMatchers(HttpMethod.GET, "/api/v1/announcements").permitAll()
                // Tải tệp về: thẻ <img> không gắn được Bearer; quyền với tệp riêng tư do UploadService kiểm tra.
                .requestMatchers(HttpMethod.GET, "/api/v1/uploads/*").permitAll()
                // Swagger UI và đặc tả OpenAPI để demo (tắt bằng SPRINGDOC_ENABLED=false).
                .requestMatchers(HttpMethod.GET, "/v3/api-docs", "/v3/api-docs/**",
                    "/swagger-ui.html", "/swagger-ui/**").permitAll()
                // Các module khác thêm API công khai tại đây.
                .anyRequest().authenticated())
            .oauth2ResourceServer(resourceServer -> resourceServer
                .bearerTokenResolver(bearerTokenResolver())
                .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter))
                .authenticationEntryPoint(authenticationEntryPoint)
                .accessDeniedHandler(accessDeniedHandler))
            .exceptionHandling(exceptions -> exceptions
                .authenticationEntryPoint(authenticationEntryPoint)
                .accessDeniedHandler(accessDeniedHandler));

        // Chỉ bật đăng nhập Google khi đã cấu hình client (profile "google").
        ClientRegistrationRepository registrations = clientRegistrations.getIfAvailable();

        if (registrations != null) {
            DefaultOAuth2AuthorizationRequestResolver resolver =
                new DefaultOAuth2AuthorizationRequestResolver(
                    registrations,
                    OAuth2AuthorizationRequestRedirectFilter.DEFAULT_AUTHORIZATION_REQUEST_BASE_URI
                );
            resolver.setAuthorizationRequestCustomizer(
                OAuth2AuthorizationRequestCustomizers.withPkce()
            );

            http.oauth2Login(oauth2 -> oauth2
                .authorizationEndpoint(endpoint -> endpoint
                    .authorizationRequestResolver(resolver))
                .successHandler(googleSuccessHandler)
                .failureHandler(googleFailureHandler));
        }

        return http.build();
    }

    /**
     * Cookie XSRF-TOKEN cho JavaScript đọc và gửi lại qua header X-XSRF-TOKEN
     * (Axios làm việc này tự động với request cùng origin). Đây không phải bí mật
     * đăng nhập. Hạn dài hơn phiên để lần refresh khi mở lại trang vẫn có token.
     */
    private CsrfTokenRepository csrfTokenRepository() {
        CookieCsrfTokenRepository issuing = csrfCookieRepository(
            properties.sessionTtl().plus(Duration.ofDays(1))
        );
        // Customizer ghi đè maxAge cả khi xóa token, biến cookie xóa (Max-Age=0) thành cookie
        // rỗng sống 8 ngày. Xóa thì dùng repository không đặt maxAge.
        CookieCsrfTokenRepository clearing = csrfCookieRepository(null);

        return new CsrfTokenRepository() {
            @Override
            public CsrfToken generateToken(HttpServletRequest request) {
                return issuing.generateToken(request);
            }

            @Override
            public void saveToken(
                    CsrfToken token,
                    HttpServletRequest request,
                    HttpServletResponse response
            ) {
                (token == null ? clearing : issuing).saveToken(token, request, response);
            }

            @Override
            public CsrfToken loadToken(HttpServletRequest request) {
                return issuing.loadToken(request);
            }
        };
    }

    private CookieCsrfTokenRepository csrfCookieRepository(Duration maxAge) {
        CookieCsrfTokenRepository repository = CookieCsrfTokenRepository.withHttpOnlyFalse();

        repository.setCookiePath("/");
        repository.setCookieCustomizer(cookie -> {
            cookie.secure(properties.cookie().secure()).sameSite("Lax");
            if (maxAge != null) {
                cookie.maxAge(maxAge);
            }
        });

        return repository;
    }

    /**
     * Các endpoint auth công khai không đọc Bearer: access token cũ còn nằm trong bộ
     * nhớ frontend không được làm hỏng đăng nhập hay refresh. IPN và Return URL của VNPAY
     * do VNPAY hoặc trình duyệt gọi tới, xác thực bằng chữ ký nên cũng bỏ qua Bearer.
     */
    private static BearerTokenResolver bearerTokenResolver() {
        DefaultBearerTokenResolver delegate = new DefaultBearerTokenResolver();

        return request -> {
            String uri = request.getRequestURI();

            return uri.startsWith(AUTH_API) || uri.startsWith(VNPAY_CALLBACKS)
                ? null
                : delegate.resolve(request);
        };
    }
}
