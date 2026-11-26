package com.knuawsteam2.backend.training;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.global.retrieval.RetrievedChunk;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class QuestionGenerationPromptTest {

    @Test
    void 사용자_입력에_주제와_유형별_수와_번호_붙은_근거가_들어간다() {
        List<RetrievedChunk> chunks = List.of(
                new RetrievedChunk("첫 조각 본문입니다.", null, 0.9),
                new RetrievedChunk("둘째 조각 본문입니다.", null, 0.8));

        String text = QuestionGenerationPrompt.userText("지진 행동요령", new QuestionCounts(2, 1, 0), chunks);

        assertThat(text).contains("레슨 주제: 지진 행동요령", "OX 2개", "객관식 1개", "순서 0개",
                "<근거 1>", "</근거 2>", "첫 조각 본문입니다.", "둘째 조각 본문입니다.");
    }

    @SuppressWarnings("unchecked")
    @Test
    void 스키마의_유형_목록이_QuestionType과_같다() {
        Map<String, Object> schema = QuestionGenerationPrompt.responseSchema();
        Map<String, Object> questions = (Map<String, Object>)
                ((Map<String, Object>) schema.get("properties")).get("questions");
        Map<String, Object> items = (Map<String, Object>) questions.get("items");
        Map<String, Object> type = (Map<String, Object>)
                ((Map<String, Object>) items.get("properties")).get("type");

        assertThat((List<String>) type.get("enum"))
                .containsExactlyElementsOf(Arrays.stream(QuestionType.values()).map(Enum::name).toList());
    }

    @Test
    void 지시문에_UI_금지_문자가_글자로_들어가지_않는다() {
        assertThat(QuestionGenerationPrompt.SYSTEM_INSTRUCTION)
                .doesNotContain("\u00B7")
                .doesNotContain("\u2014");
    }

    @Test
    void 지시문에_인용문_개수와_한_근거_규칙과_보기_길이가_들어간다() {
        assertThat(QuestionGenerationPrompt.SYSTEM_INSTRUCTION)
                .contains("문제마다 1개에서 3개", "한 근거 안에서만", "보기는 15자 안쪽");
    }

    @Test
    void 지시문에_해요체_말투_규칙이_들어간다() {
        assertThat(QuestionGenerationPrompt.SYSTEM_INSTRUCTION)
                .contains("문제와 해설은 \"~해요\" 체로 끝내", "\"~하세요\", \"~한다\", \"~합니다\"는 쓰지 마");
    }
}
