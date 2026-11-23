package com.knuawsteam2.backend.global.security;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * application.yml의 jwt 설정을 담는다.
 *
 * @param secret                 HS256 서명 키 (Base64)
 * @param accessTokenExpiry      보호자 access token 유효기간 (예: 24h)
 * @param childAccessTokenExpiry 아이 access token 유효기간 (예: 30d). 재난이 났을 때 로그아웃돼 있지 않게 길게 둔다.
 */
@ConfigurationProperties("jwt")
public record JwtProperties(String secret, Duration accessTokenExpiry, Duration childAccessTokenExpiry) {

    public Duration expiryOf(Role role) {
        // enum switch에 default를 두지 않았다. 역할이 새로 생기면 여기서 컴파일 에러가 나서 빠뜨리지 않는다.
        return switch (role) {
            case GUARDIAN -> accessTokenExpiry;
            case CHILD -> childAccessTokenExpiry;
        };
    }
}
