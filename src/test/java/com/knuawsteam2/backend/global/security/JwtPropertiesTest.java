package com.knuawsteam2.backend.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class JwtPropertiesTest {

    private static final String SECRET = "any-secret";

    @Test
    void 역할마다_설정한_유효기간을_돌려준다() {
        JwtProperties properties = new JwtProperties(SECRET, Duration.ofHours(24), Duration.ofDays(30));

        assertThat(properties.expiryOf(Role.GUARDIAN)).isEqualTo(Duration.ofHours(24));
        assertThat(properties.expiryOf(Role.CHILD)).isEqualTo(Duration.ofDays(30));
    }

    @Test
    void 관리자_토큰_유효기간은_보호자와_같다() {
        JwtProperties properties = new JwtProperties(SECRET, Duration.ofHours(24), Duration.ofDays(30));

        assertThat(properties.expiryOf(Role.ADMIN)).isEqualTo(properties.expiryOf(Role.GUARDIAN));
    }

    @Test
    void 아이_토큰_유효기간_설정이_없으면_서버가_뜨지_않는다() {
        assertThatThrownBy(() -> new JwtProperties(SECRET, Duration.ofHours(24), null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("child-access-token-expiry");
    }

    @Test
    void 보호자_토큰_유효기간이_0_이하면_서버가_뜨지_않는다() {
        assertThatThrownBy(() -> new JwtProperties(SECRET, Duration.ZERO, Duration.ofDays(30)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("access-token-expiry");
    }
}
