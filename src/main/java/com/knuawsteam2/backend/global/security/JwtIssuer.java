package com.knuawsteam2.backend.global.security;

import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/**
 * 로그인에 성공한 사용자에게 access token을 발급한다.
 * 토큰 검증은 Spring Security(Resource Server)가 JwtDecoder로 한다.
 */
@Component
@RequiredArgsConstructor
public class JwtIssuer {

    public static final String ROLE_CLAIM = "role";

    private final JwtEncoder jwtEncoder;
    private final JwtProperties jwtProperties;

    public String issueAccessToken(Long id, Role role) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(String.valueOf(id))
                .claim(ROLE_CLAIM, role.name())
                .issuedAt(now)
                .expiresAt(now.plus(jwtProperties.accessTokenExpiry()))
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();
    }
}
