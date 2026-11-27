package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class AlertVoicePropertiesTest {

    @Test
    void 모두_비어_있으면_기본값을_쓴다() {
        AlertVoiceProperties properties = new AlertVoiceProperties(null, null, null, null, null, 0);

        assertThat(properties.provider()).isEqualTo("none");
        assertThat(properties.voiceId()).isEqualTo("Seoyeon");
        assertThat(properties.engine()).isEqualTo("generative");
        assertThat(properties.attemptTimeout()).isEqualTo(Duration.ofSeconds(5));
        assertThat(properties.totalTimeout()).isEqualTo(Duration.ofSeconds(10));
        assertThat(properties.cacheSize()).isEqualTo(200);
    }

    @Test
    void provider는_대소문자를_무시하고_소문자로_맞춘다() {
        AlertVoiceProperties properties = new AlertVoiceProperties(" Polly ", null, "Neural", null, null, 0);

        assertThat(properties.provider()).isEqualTo("polly");
        assertThat(properties.engine()).isEqualTo("neural");
    }

    @Test
    void 모르는_provider면_설정_키를_알려_주며_실패한다() {
        assertThatThrownBy(() -> new AlertVoiceProperties("memory", null, null, null, null, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("alert.voice.provider");
    }

    @Test
    void 모르는_engine이면_설정_키를_알려_주며_실패한다() {
        assertThatThrownBy(() -> new AlertVoiceProperties(null, null, "turbo", null, null, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("alert.voice.engine");
    }

    @Test
    void attemptTimeout이_0이면_실패한다() {
        assertThatThrownBy(() -> new AlertVoiceProperties(null, null, null, Duration.ZERO, null, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("alert.voice.attempt-timeout");
    }

    @Test
    void totalTimeout이_attemptTimeout보다_짧으면_실패한다() {
        assertThatThrownBy(() ->
                        new AlertVoiceProperties(null, null, null, Duration.ofSeconds(5), Duration.ofSeconds(3), 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("alert.voice.total-timeout");
    }

    @Test
    void cacheSize가_음수면_실패한다() {
        assertThatThrownBy(() -> new AlertVoiceProperties(null, null, null, null, null, -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("alert.voice.cache-size");
    }
}
