package com.knuawsteam2.backend.push;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class PushPropertiesTest {

    @Test
    void VAPID_설정이_모두_비어_있으면_비활성화된다() {
        PushProperties properties = new PushProperties(
                new PushProperties.Vapid("", "   ", null), null, null, null);

        assertThat(properties.enabled()).isFalse();
        assertThat(properties.connectTimeout()).isEqualTo(Duration.ofSeconds(5));
        assertThat(properties.readTimeout()).isEqualTo(Duration.ofSeconds(10));
        assertThat(properties.ttl()).isEqualTo(Duration.ofHours(1));
    }

    @Test
    void VAPID_설정이_모두_있으면_활성화되고_공백을_정리한다() {
        PushProperties properties = new PushProperties(
                new PushProperties.Vapid(" pub-key ", " priv-key ", " mailto:test@example.com "),
                Duration.ofSeconds(3),
                Duration.ofSeconds(8),
                Duration.ofMinutes(30));

        assertThat(properties.enabled()).isTrue();
        assertThat(properties.vapid().publicKey()).isEqualTo("pub-key");
        assertThat(properties.vapid().privateKey()).isEqualTo("priv-key");
        assertThat(properties.vapid().subject()).isEqualTo("mailto:test@example.com");
        assertThat(properties.vapid().toString()).doesNotContain("priv-key").contains("[PROTECTED]");
    }

    @Test
    void VAPID_설정_일부만_넣으면_예외가_난다() {
        assertThatThrownBy(() -> new PushProperties.Vapid("pub-key", null, "mailto:test@example.com"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new PushProperties.Vapid("pub-key", "priv-key", ""))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void subject가_mailto나_https가_아니면_예외가_난다() {
        assertThatThrownBy(() -> new PushProperties.Vapid("pub-key", "priv-key", "test@example.com"))
                .isInstanceOf(IllegalStateException.class);
    }
}
