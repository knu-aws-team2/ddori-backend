package com.knuawsteam2.backend.global.security;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * application.yml의 jwt 설정을 담는다.
 *
 * @param secret            HS256 서명 키 (Base64)
 * @param accessTokenExpiry access token 유효기간 (예: 24h)
 */
@ConfigurationProperties("jwt")
public record JwtProperties(String secret, Duration accessTokenExpiry) {
}
