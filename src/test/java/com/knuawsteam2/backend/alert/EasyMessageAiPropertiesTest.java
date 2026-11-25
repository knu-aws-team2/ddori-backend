package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class EasyMessageAiPropertiesTest {

    @Test
    void 값을_주지_않으면_기본값을_쓴다() {
        EasyMessageAiProperties properties = new EasyMessageAiProperties(null, null, null, null);

        assertThat(properties.model()).isEqualTo("gemini-3.5-flash-lite");
        assertThat(properties.thinkingLevel()).isEqualTo("minimal");
        assertThat(properties.maxOutputTokens()).isEqualTo(2048);
        assertThat(properties.temperature()).isEqualTo(0.2);
    }

    @Test
    void 공백_모델은_기본값으로_바뀐다() {
        EasyMessageAiProperties properties = new EasyMessageAiProperties(" ", "low", 100, 0.5);

        assertThat(properties.model()).isEqualTo("gemini-3.5-flash-lite");
        assertThat(properties.thinkingLevel()).isEqualTo("low");
    }

    @Test
    void 공백_thinkingLevel은_null이다() {
        EasyMessageAiProperties properties = new EasyMessageAiProperties("m", " ", 100, 0.5);

        assertThat(properties.thinkingLevel()).isNull();
    }

    @Test
    void maxOutputTokens가_0이면_예외다() {
        assertThatThrownBy(() -> new EasyMessageAiProperties("m", "minimal", 0, 0.2))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
