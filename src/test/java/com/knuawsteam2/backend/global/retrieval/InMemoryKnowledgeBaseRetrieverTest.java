package com.knuawsteam2.backend.global.retrieval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class InMemoryKnowledgeBaseRetrieverTest {

    private static final String FIRE_A = "불이 나면 낮게 기어서 밖으로 나가요.";
    private static final String FIRE_B = "화재 때 엘리베이터를 타지 않고 계단으로 가요. 흔들리지 않아도 마찬가지예요.";
    private static final String QUAKE = "지진이 나면 튼튼한 책상 아래로 들어가요.";

    private final FakeEmbedder embedder = new FakeEmbedder();
    private final MutableClock clock = new MutableClock();

    private final List<ActionGuideSection> sections = List.of(
            new ActionGuideSection("fire.md", "화재 행동요령", "https://example.org/fire", "불이 났을 때", FIRE_A),
            new ActionGuideSection("fire.md", "화재 행동요령", "https://example.org/fire", "엘리베이터", FIRE_B),
            new ActionGuideSection("earthquake.md", "지진 행동요령", "https://example.org/quake", "지진이 났을 때", QUAKE));

    private InMemoryKnowledgeBaseRetriever retriever() {
        return retriever(new RetrievalProperties.Memory(null, null, null, null, null, Duration.ofMinutes(1)));
    }

    private InMemoryKnowledgeBaseRetriever retriever(RetrievalProperties.Memory memory) {
        return new InMemoryKnowledgeBaseRetriever(sections, embedder, memory, clock);
    }

    @Test
    void 질문과_가까운_조각을_점수_내림차순으로_돌려준다() {
        List<RetrievedChunk> result = retriever().retrieve("불이 나면");

        assertThat(result).hasSize(2);
        RetrievedChunk first = result.get(0);
        assertThat(first.text()).isEqualTo(FIRE_A);
        assertThat(first.sourceUri()).isEqualTo("classpath:action-guides/fire.md");
        assertThat(first.sourceTitle()).isEqualTo("화재 행동요령");
        assertThat(first.sourceUrl()).isEqualTo("https://example.org/fire");
        assertThat(first.score()).isBetween(0.0, 1.0);
        assertThat(result.get(0).score()).isGreaterThan(result.get(1).score());
        assertThat(result.get(1).text()).isEqualTo(FIRE_B);
    }

    @Test
    void 기준값_미만은_버리고_최대_개수만_돌려준다() {
        var memory = new RetrievalProperties.Memory(null, null, null, 1, 0.6, null);

        assertThat(retriever(memory).retrieve("불이 나면")).hasSize(1);

        var strict = new RetrievalProperties.Memory(null, null, null, 5, 0.9, null);
        assertThat(retriever(strict).retrieve("불이 나면")).hasSize(1);
    }

    @Test
    void 관련_없는_질문은_빈_리스트다() {
        assertThat(retriever().retrieve("급식 메뉴")).isEmpty();
    }

    @Test
    void 빈_질문은_임베딩을_부르지_않고_빈_리스트다() {
        InMemoryKnowledgeBaseRetriever retriever = retriever();

        assertThat(retriever.retrieve(null)).isEmpty();
        assertThat(retriever.retrieve("")).isEmpty();
        assertThat(retriever.retrieve("  ")).isEmpty();
        assertThat(embedder.calls.get()).isZero();
    }

    @Test
    void 문서는_DOCUMENT와_제목_및_소제목으로_질문은_QUERY와_빈_제목으로_임베딩한다() {
        retriever().retrieve("불이 나면");

        assertThat(embedder.recorded).containsExactly(
                new EmbedCall(EmbeddingTask.DOCUMENT, "화재 행동요령 > 불이 났을 때"),
                new EmbedCall(EmbeddingTask.DOCUMENT, "화재 행동요령 > 엘리베이터"),
                new EmbedCall(EmbeddingTask.DOCUMENT, "지진 행동요령 > 지진이 났을 때"),
                new EmbedCall(EmbeddingTask.QUERY, null));
    }

    @Test
    void warmUp_뒤_검색은_색인을_다시_만들지_않는다() {
        InMemoryKnowledgeBaseRetriever retriever = retriever();

        retriever.warmUp();
        retriever.retrieve("불이 나면");
        retriever.retrieve("지진이 나면");

        assertThat(embedder.calls.get()).isEqualTo(sections.size() + 2);
    }

    @Test
    void 동시에_검색해도_색인은_한번만_만든다() throws Exception {
        embedder.documentDelayMillis = 30;
        InMemoryKnowledgeBaseRetriever retriever = retriever();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<List<RetrievedChunk>>> futures = List.of(
                    pool.submit(() -> {
                        start.await();
                        return retriever.retrieve("불이 나면");
                    }),
                    pool.submit(() -> {
                        start.await();
                        return retriever.retrieve("불이 나면");
                    }));
            start.countDown();
            for (Future<List<RetrievedChunk>> future : futures) {
                assertThat(future.get(10, TimeUnit.SECONDS)).isNotEmpty();
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(embedder.calls.get()).isEqualTo(sections.size() + 2);
    }

    @Test
    void 색인_실패는_warmUp에서_던지지_않고_검색은_실패한다() {
        embedder.failAll = true;
        InMemoryKnowledgeBaseRetriever retriever = retriever();

        assertThatCode(retriever::warmUp).doesNotThrowAnyException();
        assertThatThrownBy(() -> retriever.retrieve("불이 나면")).isInstanceOf(KnowledgeBaseRetrievalException.class);
    }

    @Test
    void 실패_후_재시도_간격_안에서는_임베딩을_부르지_않는다() {
        embedder.failAll = true;
        InMemoryKnowledgeBaseRetriever retriever = retriever();
        retriever.warmUp();
        int callsAfterFailure = embedder.calls.get();

        clock.advance(Duration.ofSeconds(30));

        assertThatThrownBy(() -> retriever.retrieve("불이 나면"))
                .isInstanceOf(KnowledgeBaseRetrievalException.class)
                .hasMessage("근거 색인이 아직 준비되지 않았다.");
        assertThat(embedder.calls.get()).isEqualTo(callsAfterFailure);
    }

    @Test
    void 간격이_지나면_다시_만들어_성공한다() {
        embedder.failAll = true;
        InMemoryKnowledgeBaseRetriever retriever = retriever();
        retriever.warmUp();

        embedder.failAll = false;
        clock.advance(Duration.ofMinutes(2));

        assertThat(retriever.retrieve("불이 나면")).isNotEmpty();
    }

    @Test
    void 조각_하나라도_실패하면_색인을_두지_않는다() {
        embedder.failOnText = QUAKE;
        InMemoryKnowledgeBaseRetriever retriever = retriever();
        retriever.warmUp();

        assertThatThrownBy(() -> retriever.retrieve("불이 나면"))
                .isInstanceOf(KnowledgeBaseRetrievalException.class);

        embedder.failOnText = null;
        clock.advance(Duration.ofMinutes(2));
        embedder.calls.set(0);
        assertThat(retriever.retrieve("불이 나면")).isNotEmpty();
        assertThat(embedder.calls.get()).isEqualTo(sections.size() + 1);
    }

    @Test
    void 질문_임베딩_실패와_차원_불일치는_KnowledgeBaseRetrievalException() {
        InMemoryKnowledgeBaseRetriever retriever = retriever();
        retriever.warmUp();

        embedder.failOnText = "불이 나면";
        assertThatThrownBy(() -> retriever.retrieve("불이 나면"))
                .isInstanceOf(KnowledgeBaseRetrievalException.class)
                .hasMessage("질문 임베딩에 실패했다.")
                .hasCauseInstanceOf(IllegalStateException.class);

        embedder.failOnText = null;
        embedder.queryDimensions = 5;
        assertThatThrownBy(() -> retriever.retrieve("불이 나면"))
                .isInstanceOf(KnowledgeBaseRetrievalException.class)
                .hasMessage("임베딩 차원이 색인과 다르다.");
    }

    @Test
    void 영벡터는_점수_0이다() {
        embedder.zeroVectorFor = "영벡터";
        var memory = new RetrievalProperties.Memory(null, null, null, null, 0.0, null);

        List<RetrievedChunk> result = retriever(memory).retrieve("영벡터");

        assertThat(result).isNotEmpty();
        assertThat(result).allSatisfy(chunk -> assertThat(chunk.score()).isEqualTo(0.0));
    }

    @Test
    void 로그에_질문과_본문을_남기지_않는다(CapturedOutput output) {
        InMemoryKnowledgeBaseRetriever retriever = retriever();
        retriever.retrieve("비밀질문 불이 나면");
        embedder.failOnText = "비밀질문 실패";
        assertThatThrownBy(() -> retriever.retrieve("비밀질문 실패")).isInstanceOf(KnowledgeBaseRetrievalException.class);

        InMemoryKnowledgeBaseRetriever failing = retriever();
        embedder.failOnText = QUAKE;
        failing.warmUp();

        assertThat(output.getAll()).contains("근거 색인 완료").contains("근거 색인 실패");
        assertThat(output.getAll()).doesNotContain("비밀질문").doesNotContain(FIRE_A).doesNotContain(QUAKE);
    }

    private record EmbedCall(EmbeddingTask task, String title) {}

    private static final class FakeEmbedder implements TextEmbedder {
        final AtomicInteger calls = new AtomicInteger();
        final List<EmbedCall> recorded = new CopyOnWriteArrayList<>();
        volatile boolean failAll;
        volatile String failOnText;
        volatile String zeroVectorFor;
        volatile int documentDelayMillis;
        volatile int queryDimensions = 3;

        @Override
        public TextEmbedding embed(String text, EmbeddingTask task, String title) {
            calls.incrementAndGet();
            recorded.add(new EmbedCall(task, title));
            if (failAll || text.equals(failOnText)) {
                throw new IllegalStateException("임베딩 실패");
            }
            if (task == EmbeddingTask.DOCUMENT && documentDelayMillis > 0) {
                try {
                    Thread.sleep(documentDelayMillis);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            if (text.equals(zeroVectorFor)) {
                return new TextEmbedding(new float[3], false);
            }
            float[] v = new float[3];
            if (text.contains("불") || text.contains("화재") || text.contains("엘리베이터")) {
                v[0] = 1;
            }
            if (text.contains("지진") || text.contains("흔들")) {
                v[1] = 1;
            }
            if (v[0] == 0 && v[1] == 0) {
                v[2] = 1;
            }
            if (task == EmbeddingTask.QUERY && queryDimensions != 3) {
                return new TextEmbedding(new float[queryDimensions], false);
            }
            return new TextEmbedding(v, false);
        }
    }

    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T00:00:00Z");

        void advance(Duration d) {
            now = now.plus(d);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
