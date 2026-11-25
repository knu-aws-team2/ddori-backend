package com.knuawsteam2.backend.global.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class VertexAiPropertiesTest {

    private static VertexAiProperties props(Duration connect, Duration read, Duration retry, String credentials) {
        return new VertexAiProperties("p", null, null, credentials, connect, read, retry);
    }

    @Test
    void 값이_없으면_기본값을_쓴다() {
        VertexAiProperties p = new VertexAiProperties(null, null, null, null, null, null, null);

        assertThat(p.projectId()).isNull();
        assertThat(p.location()).isEqualTo("global");
        assertThat(p.baseUrl()).isEqualTo("https://aiplatform.googleapis.com");
        assertThat(p.connectTimeout()).isEqualTo(Duration.ofSeconds(5));
        assertThat(p.readTimeout()).isEqualTo(Duration.ofSeconds(30));
        assertThat(p.retryDelay()).isEqualTo(Duration.ofSeconds(1));
    }

    @Test
    void 연결_시간이_0_이하면_예외() {
        assertThatThrownBy(() -> props(Duration.ZERO, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> props(Duration.ofSeconds(-1), null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 읽기_시간이_0_이하면_예외() {
        assertThatThrownBy(() -> props(null, Duration.ZERO, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> props(null, Duration.ofSeconds(-1), null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 재시도_대기는_음수면_예외이고_0은_허용한다() {
        assertThatThrownBy(() -> props(null, null, Duration.ofMillis(-1), null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(props(null, null, Duration.ZERO, null).retryDelay()).isEqualTo(Duration.ZERO);
    }

    @Test
    void toString은_자격_증명을_가린다() {
        String text = props(null, null, null, "secret").toString();

        assertThat(text).doesNotContain("secret").contains("[PROTECTED]");
    }
}
