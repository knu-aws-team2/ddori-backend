package com.knuawsteam2.backend.global.security;

import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * JWT를 만드는 JwtEncoder와 검증하는 JwtDecoder를 등록한다.
 * 우리 서버가 발급과 검증을 모두 하므로 비밀키 하나로 서명하는 HS256을 쓴다.
 */
@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class JwtConfig {

    // HS256은 256비트(32바이트) 이상의 키가 필요하다.
    private static final int MIN_KEY_BYTES = 32;

    /**
     * 서명 키를 만든다. 키가 없거나 짧으면 첫 로그인이 아니라 서버를 띄울 때 바로 실패시킨다.
     */
    @Bean
    SecretKey jwtSecretKey(JwtProperties properties) {
        String secret = properties.secret();
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT 서명 키가 없습니다. 환경변수 JWT_SECRET을 넣어 주세요.");
        }
        byte[] keyBytes = Base64.getDecoder().decode(secret.trim());
        if (keyBytes.length < MIN_KEY_BYTES) {
            throw new IllegalStateException(
                    "JWT 서명 키는 32바이트 이상이어야 합니다. 만드는 법: openssl rand -base64 32");
        }
        return new SecretKeySpec(keyBytes, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
        return NimbusJwtEncoder.withSecretKey(jwtSecretKey)
                .algorithm(MacAlgorithm.HS256)
                .build();
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey jwtSecretKey) {
        return NimbusJwtDecoder.withSecretKey(jwtSecretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
    }
}
