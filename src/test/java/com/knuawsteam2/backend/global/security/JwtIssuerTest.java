package com.knuawsteam2.backend.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.Base64;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

class JwtIssuerTest {

    private static final String SECRET = "VjpZEDC7r83CBPOS2XviJ35Ia23to+ozxQHDVX6NLxY=";

    private final JwtConfig jwtConfig = new JwtConfig();
    private final JwtProperties properties = new JwtProperties(SECRET, Duration.ofHours(24), Duration.ofDays(30));
    private final SecretKey secretKey = jwtConfig.jwtSecretKey(properties);
    private final JwtIssuer jwtIssuer = new JwtIssuer(jwtConfig.jwtEncoder(secretKey), properties);
    private final JwtDecoder jwtDecoder = jwtConfig.jwtDecoder(secretKey);

    @Test
    void 발급한_토큰에는_id_역할_유효기간이_들어간다() {
        String token = jwtIssuer.issueAccessToken(1L, Role.GUARDIAN);

        Jwt jwt = jwtDecoder.decode(token);
        assertThat(jwt.getSubject()).isEqualTo("1");
        assertThat(jwt.getClaimAsString(JwtIssuer.ROLE_CLAIM)).isEqualTo("GUARDIAN");
        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(Duration.ofHours(24));
    }

    @Test
    void 아이_토큰은_아이_유효기간으로_발급된다() {
        String token = jwtIssuer.issueAccessToken(7L, Role.CHILD);

        Jwt jwt = jwtDecoder.decode(token);
        assertThat(jwt.getSubject()).isEqualTo("7");
        assertThat(jwt.getClaimAsString(JwtIssuer.ROLE_CLAIM)).isEqualTo("CHILD");
        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(Duration.ofDays(30));
    }

    @Test
    void 내용을_바꾼_토큰은_검증에_실패한다() {
        String token = jwtIssuer.issueAccessToken(1L, Role.GUARDIAN);
        String[] parts = token.split("\\.");
        // payload의 sub를 2로 바꾼다. 서명은 원래 것 그대로다.
        String forgedPayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"sub\":\"2\",\"role\":\"GUARDIAN\"}".getBytes());
        String forged = parts[0] + "." + forgedPayload + "." + parts[2];

        assertThatThrownBy(() -> jwtDecoder.decode(forged))
                .isInstanceOf(BadJwtException.class);
    }

    @Test
    void 다른_키로_서명한_토큰은_검증에_실패한다() {
        JwtProperties otherProperties = new JwtProperties(
                "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=", Duration.ofHours(24), Duration.ofDays(30));
        SecretKey otherKey = jwtConfig.jwtSecretKey(otherProperties);
        String tokenFromOtherServer = new JwtIssuer(jwtConfig.jwtEncoder(otherKey), otherProperties)
                .issueAccessToken(1L, Role.GUARDIAN);

        assertThatThrownBy(() -> jwtDecoder.decode(tokenFromOtherServer))
                .isInstanceOf(BadJwtException.class);
    }
}
