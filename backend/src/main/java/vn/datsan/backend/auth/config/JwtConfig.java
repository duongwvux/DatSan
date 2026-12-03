package vn.datsan.backend.auth.config;

import java.io.IOException;
import java.io.InputStream;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.RSAPublicKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ResourceLoader;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;

/** Khóa RS256 và bộ ký/kiểm tra access JWT do DatSan phát. */
@Configuration
public class JwtConfig {
    private static final Logger log = LoggerFactory.getLogger(JwtConfig.class);

    @Bean
    RSAKey jwtSigningKey(AuthProperties properties, ResourceLoader resources)
            throws GeneralSecurityException, IOException {
        String location = properties.jwt().privateKeyLocation();
        RSAPrivateKey privateKey;
        RSAPublicKey publicKey;

        if (location == null || location.isBlank()) {
            log.warn(
                "datsan.auth.jwt.private-key-location is not set: using an ephemeral RSA key. "
                    + "Access tokens issued before a restart become invalid. "
                    + "Do not use this configuration in production."
            );

            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);

            var keyPair = generator.generateKeyPair();
            privateKey = (RSAPrivateKey) keyPair.getPrivate();
            publicKey = (RSAPublicKey) keyPair.getPublic();
        } else {
            try (InputStream input = resources.getResource(location).getInputStream()) {
                privateKey = RsaKeyConverters.pkcs8().convert(input);
            }

            if (!(privateKey instanceof RSAPrivateCrtKey crtKey)) {
                throw new IllegalStateException(
                    "Khóa JWT phải là khóa riêng RSA dạng PKCS#8 có đủ tham số CRT"
                );
            }

            publicKey = (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(
                new RSAPublicKeySpec(crtKey.getModulus(), crtKey.getPublicExponent())
            );
        }

        return new RSAKey.Builder(publicKey)
            .privateKey(privateKey)
            .keyID(properties.jwt().keyId())
            .build();
    }

    @Bean
    JwtEncoder jwtEncoder(RSAKey jwtSigningKey) {
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(jwtSigningKey)));
    }

    @Bean
    JwtDecoder jwtDecoder(RSAKey jwtSigningKey, AuthProperties properties, Clock clock)
            throws GeneralSecurityException {
        RSAPublicKey publicKey;

        try {
            publicKey = jwtSigningKey.toRSAPublicKey();
        } catch (com.nimbusds.jose.JOSEException ex) {
            throw new GeneralSecurityException("Không đọc được khóa công khai JWT", ex);
        }

        // Cố định thuật toán; token ký bằng thuật toán khác bị từ chối.
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(publicKey)
            .signatureAlgorithm(SignatureAlgorithm.RS256)
            .build();

        JwtTimestampValidator timestamps = new JwtTimestampValidator(Duration.ZERO);
        timestamps.setClock(clock);

        String audience = properties.jwt().audience();

        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<Jwt>(
            timestamps,
            new JwtIssuerValidator(properties.jwt().issuer()),
            new JwtClaimValidator<List<String>>(
                JwtClaimNames.AUD,
                aud -> aud != null && aud.contains(audience)
            )
        ));

        return decoder;
    }
}
