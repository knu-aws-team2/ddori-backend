package com.knuawsteam2.backend.training;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.global.retrieval.FakeKnowledgeBaseRetriever;
import com.knuawsteam2.backend.global.retrieval.RetrievedChunk;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class FakeQuestionGeneratorTest {

    private final List<RetrievedChunk> chunks = new FakeKnowledgeBaseRetriever().retrieve("지진");
    private final FakeQuestionGenerator generator = new FakeQuestionGenerator();

    @Test
    void 요청한_유형별_수만큼_규칙에_맞게_만든다() {
        List<GeneratedQuestion> result = generator.generate("주제", new QuestionCounts(2, 1, 1), chunks);

        assertThat(result).filteredOn(q -> q.type() == QuestionType.OX).hasSize(2)
                .allSatisfy(q -> {
                    assertThat(q.options()).containsExactly("O", "X");
                    assertThat(q.answer()).hasSize(1);
                    assertThat(q.options()).containsAll(q.answer());
                });
        assertThat(result).filteredOn(q -> q.type() == QuestionType.MULTIPLE_CHOICE).hasSize(1)
                .allSatisfy(q -> {
                    assertThat(q.options()).hasSize(3).doesNotHaveDuplicates();
                    assertThat(q.answer()).hasSize(1);
                    assertThat(q.options()).containsAll(q.answer());
                });
        assertThat(result).filteredOn(q -> q.type() == QuestionType.ORDERING).hasSize(1)
                .allSatisfy(q -> {
                    assertThat(q.options()).hasSize(3).doesNotHaveDuplicates();
                    assertThat(q.answer()).isEqualTo(q.options());
                });
        assertThat(new HashSet<>(result.stream().map(GeneratedQuestion::question).toList())).hasSize(4);
    }

    @Test
    void 글자_수와_금지_문자_규칙을_지킨다() {
        List<GeneratedQuestion> result = generator.generate("주제", new QuestionCounts(2, 2, 2), chunks);

        for (GeneratedQuestion q : result) {
            assertThat(q.question().codePointCount(0, q.question().length())).isLessThanOrEqualTo(50);
            assertThat(q.explanation().codePointCount(0, q.explanation().length())).isLessThanOrEqualTo(50);
            assertThat(q.options()).allSatisfy(o ->
                    assertThat(o.codePointCount(0, o.length())).isLessThanOrEqualTo(30));
            String all = q.question() + String.join("", q.options()) + q.explanation();
            for (int banned : new int[] {0xB7, 0x318D, 0x2022, 0x2027, 0x30FB, 0x2014, 0x2015}) {
                assertThat(all.indexOf(banned)).isNegative();
            }
            assertThat(all).containsPattern("[\\uAC00-\\uD7A3]");
        }
    }

    @Test
    void 인용문은_첫_조각_본문에_그대로_들어_있고_10자_이상이다() {
        List<GeneratedQuestion> result = generator.generate("주제", new QuestionCounts(2, 1, 1), chunks);

        for (GeneratedQuestion q : result) {
            assertThat(q.sourceQuotes()).isNotEmpty().allSatisfy(quote -> {
                assertThat(chunks.get(0).text()).contains(quote);
                assertThat(quote.replaceAll("\\s", "").length()).isGreaterThanOrEqualTo(10);
            });
        }
        assertThat(generator.name()).isEqualTo("fake");
    }
}
