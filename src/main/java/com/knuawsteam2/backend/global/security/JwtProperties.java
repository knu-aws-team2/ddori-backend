package com.knuawsteam2.backend.global.security;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * application.yml의 jwt 설정을 담는다.
 *
 * @param secret                 HS256 서명 키 (Base64)
 * @param accessTokenExpiry      보호자 access token 유효기간 (예: 24h). 관리자 토큰도 같은 값을 쓴다.
 * @param childAccessTokenExpiry 아이 access token 유효기간 (예: 30d). 재난이 났을 때 로그아웃돼 있지 않게 길게 둔다.
 */
@ConfigurationProperties("jwt")
public record JwtProperties(String secret, Duration accessTokenExpiry, Duration childAccessTokenExpiry) {

    // 유효기간 설정이 빠지면 첫 로그인에서 500이 나는 대신, 서버를 띄울 때 바로 실패시킨다.
    public JwtProperties {
        requirePositive(accessTokenExpiry, "jwt.access-token-expiry");
        requirePositive(childAccessTokenExpiry, "jwt.child-access-token-expiry");
    }

    private static void requirePositive(Duration expiry, String name) {
        if (expiry == null || expiry.isZero() || expiry.isNegative()) {
            throw new IllegalStateException(name + " 설정이 없거나 0 이하입니다. application.yml을 확인해 주세요.");
        }
    }

    public Duration expiryOf(Role role) {
        // enum switch에 default를 두지 않았다. 역할이 새로 생기면 여기서 컴파일 에러가 나서 빠뜨리지 않는다.
        return switch (role) {
            case GUARDIAN, ADMIN -> accessTokenExpiry;
            case CHILD -> childAccessTokenExpiry;
        };
    }
}
