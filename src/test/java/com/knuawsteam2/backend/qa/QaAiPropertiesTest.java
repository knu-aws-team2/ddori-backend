package com.knuawsteam2.backend.qa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class QaAiPropertiesTest {

    @Test
    void 모두_비우면_기본값을_쓴다() {
        QaAiProperties p = new QaAiProperties(null, null, null, null, null, null, null, null, null);

        assertThat(p.model()).isEqualTo("gemini-3.5-flash-lite");
        assertThat(p.thinkingLevel()).isEqualTo("minimal");
        assertThat(p.temperature()).isEqualTo(0.2);
        assertThat(p.maxOutputTokens()).isEqualTo(1024);
        assertThat(p.minScore()).isEqualTo(0.5);
        assertThat(p.maxQuoteLength()).isEqualTo(120);
        assertThat(p.maxQuotes()).isEqualTo(3);
        assertThat(p.maxQuotesPerSource()).isEqualTo(2);
        assertThat(p.maxAnswerLength()).isEqualTo(200);
    }

    @Test
    void thinkingLevel_이_빈_문자열이면_null_로_바꾼다() {
        QaAiProperties p = new QaAiProperties(null, " ", null, null, null, null, null, null, null);

        assertThat(p.thinkingLevel()).isNull();
    }

    @Test
    void minScore_가_범위를_벗어나면_거부한다() {
        assertThatThrownBy(() -> new QaAiProperties(null, null, null, null, 1.5, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new QaAiProperties(null, null, null, null, -0.1, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void maxQuotes_가_0_이면_거부한다() {
        assertThatThrownBy(() -> new QaAiProperties(null, null, null, null, null, null, 0, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
