package com.knuawsteam2.backend.training;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class QuizAiPropertiesTest {

    @Test
    void 모두_비우면_기본값을_쓴다() {
        QuizAiProperties p = new QuizAiProperties(null, null, null, null, null, null);

        assertThat(p.model()).isEqualTo("gemini-4-hydrogen");
        assertThat(p.thinkingLevel()).isEqualTo("low");
        assertThat(p.maxOutputTokens()).isEqualTo(8192);
        assertThat(p.temperature()).isNull();
        assertThat(p.maxPerType()).isEqualTo(4);
        assertThat(p.maxTotalQuestions()).isEqualTo(6);
    }

    @Test
    void 빈_추론_수준은_null로_둔다() {
        assertThat(new QuizAiProperties(null, " ", null, null, null, null).thinkingLevel()).isNull();
    }

    @Test
    void 정수_값이_1_미만이면_예외다() {
        assertThatThrownBy(() -> new QuizAiProperties(null, null, 0, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new QuizAiProperties(null, null, null, null, 0, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new QuizAiProperties(null, null, null, null, null, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
