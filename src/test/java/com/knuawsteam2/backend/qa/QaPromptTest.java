package com.knuawsteam2.backend.qa;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.global.retrieval.RetrievedChunk;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class QaPromptTest {

    @Test
    void 지시문에_또또와_해요체와_중간점_금지가_있다() {
        assertThat(QaPrompt.SYSTEM_INSTRUCTION).contains("또또", "~해요", "중간점");
    }

    @Test
    void 인용_상한_숫자가_선택기_기본값과_같다() {
        assertThat(QaPrompt.SYSTEM_INSTRUCTION).contains(
                "같은 문서에서는 " + QaAiProperties.DEFAULT_MAX_QUOTES_PER_SOURCE + "개까지",
                "모두 합쳐 " + QaAiProperties.DEFAULT_MAX_QUOTES + "개까지");
    }

    @Test
    void 지시문에_중간점과_긴_줄표_문자가_없다() {
        assertThat(QaPrompt.SYSTEM_INSTRUCTION).doesNotContain("\u00B7", "\u2014");
    }

    @Test
    void 질문과_근거를_태그로_감싼다() {
        String text = QaPrompt.userText("지진이 나면?", List.of(
                new RetrievedChunk("첫째 글", "a", 0.9), new RetrievedChunk("둘째 글", "b", 0.8)));

        assertThat(text).isEqualTo("<질문>지진이 나면?</질문>\n<근거 1>첫째 글</근거 1>\n<근거 2>둘째 글</근거 2>");
    }

    @Test
    @SuppressWarnings("unchecked")
    void 응답_스키마는_세_필드가_모두_필수다() {
        Map<String, Object> schema = QaPrompt.responseSchema();

        assertThat(schema.get("type")).isEqualTo("OBJECT");
        assertThat((List<String>) schema.get("required")).containsExactly("grounded", "answer", "quotes");
        Map<String, Object> props = (Map<String, Object>) schema.get("properties");
        assertThat(((Map<String, Object>) props.get("grounded")).get("type")).isEqualTo("BOOLEAN");
        assertThat(((Map<String, Object>) props.get("answer")).get("type")).isEqualTo("STRING");
        assertThat(((Map<String, Object>) props.get("quotes")).get("type")).isEqualTo("ARRAY");
    }
}
