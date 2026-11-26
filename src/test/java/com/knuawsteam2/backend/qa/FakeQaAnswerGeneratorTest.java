package com.knuawsteam2.backend.qa;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.global.retrieval.FakeKnowledgeBaseRetriever;
import com.knuawsteam2.backend.global.retrieval.RetrievedChunk;
import java.util.List;
import org.junit.jupiter.api.Test;

class FakeQaAnswerGeneratorTest {

    private final FakeQaAnswerGenerator generator = new FakeQaAnswerGenerator(
            new QaAiProperties(null, null, null, null, null, null, null, null, null));

    @Test
    void 첫_조각에서_인용을_하나_뽑는다() {
        List<RetrievedChunk> chunks = new FakeKnowledgeBaseRetriever().retrieve("x");

        QaDraft draft = generator.generate("x", chunks);

        assertThat(draft.grounded()).isTrue();
        assertThat(draft.answer()).isEqualTo("지진이 나면 엘리베이터는 타지 않아요. 계단으로 내려가요.");
        assertThat(draft.quotes()).hasSize(1);
        assertThat(chunks.get(0).text()).contains(draft.quotes().get(0));
        assertThat(draft.quotes().get(0).length()).isLessThanOrEqualTo(120);
    }

    @Test
    void 긴_줄은_앞_120자만_인용한다() {
        String line = "가".repeat(300);

        QaDraft draft = generator.generate("x", List.of(new RetrievedChunk(line, "a", 0.9)));

        assertThat(draft.quotes()).containsExactly("가".repeat(120));
    }

    @Test
    void 인용_최대_길이는_설정을_따른다() {
        FakeQaAnswerGenerator custom = new FakeQaAnswerGenerator(
                new QaAiProperties(null, null, null, null, null, 80, null, null, null));

        QaDraft draft = custom.generate("x", List.of(new RetrievedChunk("가".repeat(300), "a", 0.9)));

        assertThat(draft.quotes()).containsExactly("가".repeat(80));
    }

    @Test
    void 조각이_없으면_근거_없음이다() {
        QaDraft draft = generator.generate("x", List.of());

        assertThat(draft.grounded()).isFalse();
        assertThat(draft.quotes()).isEmpty();
    }
}
