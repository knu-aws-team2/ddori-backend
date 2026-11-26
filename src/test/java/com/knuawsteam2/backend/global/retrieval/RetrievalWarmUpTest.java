package com.knuawsteam2.backend.global.retrieval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.time.Clock;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class RetrievalWarmUpTest {

    /** warmUp 호출만 기록하는 메모리 검색기. 임베딩 호출은 하지 않는다. */
    private static class RecordingRetriever extends InMemoryKnowledgeBaseRetriever {

        final CountDownLatch called = new CountDownLatch(1);
        final AtomicReference<String> threadName = new AtomicReference<>();

        RecordingRetriever() {
            super(
                    List.of(),
                    (text, task, title) -> {
                        throw new AssertionError("임베딩을 부르면 안 된다.");
                    },
                    new RetrievalProperties.Memory(null, null, null, null, null, null),
                    Clock.systemUTC());
        }

        @Override
        public void warmUp() {
            threadName.set(Thread.currentThread().getName());
            called.countDown();
        }
    }

    @Test
    void 메모리_검색기면_retrieval_warmup_스레드에서_색인을_한_번_시작한다() throws Exception {
        RecordingRetriever retriever = new RecordingRetriever();

        new RetrievalWarmUp(retriever).onReady();

        assertThat(retriever.called.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(retriever.threadName.get()).isEqualTo("retrieval-warmup");
        assertThat(retriever.called.getCount()).isZero();
    }

    @Test
    void 메모리_검색기가_아니면_검색기를_건드리지_않고_예외도_내지_않는다() {
        KnowledgeBaseRetriever[] others = {
            new FakeKnowledgeBaseRetriever(),
            query -> {
                throw new AssertionError("검색을 부르면 안 된다.");
            }
        };

        for (KnowledgeBaseRetriever other : others) {
            assertThatCode(() -> new RetrievalWarmUp(other).onReady()).doesNotThrowAnyException();
        }
    }
}
