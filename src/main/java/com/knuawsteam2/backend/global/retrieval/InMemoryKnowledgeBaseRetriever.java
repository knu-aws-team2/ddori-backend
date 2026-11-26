package com.knuawsteam2.backend.global.retrieval;

import com.knuawsteam2.backend.global.ai.VertexAiException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 행동요령 원문 조각을 임베딩해 메모리에 두고 코사인 유사도로 찾는 검색기. */
public class InMemoryKnowledgeBaseRetriever implements KnowledgeBaseRetriever {

    private static final Logger log = LoggerFactory.getLogger(InMemoryKnowledgeBaseRetriever.class);
    private static final String SOURCE_URI_PREFIX = "classpath:action-guides/";

    private final List<ActionGuideSection> sections;
    private final TextEmbedder embedder;
    private final RetrievalProperties.Memory memory;
    private final Clock clock;
    private final Object buildLock = new Object();

    private volatile Index index;
    private volatile Instant lastFailureAt;

    public InMemoryKnowledgeBaseRetriever(
            List<ActionGuideSection> sections,
            TextEmbedder embedder,
            RetrievalProperties.Memory memory,
            Clock clock) {
        this.sections = List.copyOf(sections);
        this.embedder = embedder;
        this.memory = memory;
        this.clock = clock;
    }

    /** 색인이 없으면 만든다. 실패해도 예외를 던지지 않는다. */
    public void warmUp() {
        try {
            ensureIndex();
        } catch (KnowledgeBaseRetrievalException e) {
            // 실패는 buildIndex 에서 이미 기록했다.
        }
    }

    @Override
    public List<RetrievedChunk> retrieve(String query) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        if (index == null && !retryAllowed()) {
            throw new KnowledgeBaseRetrievalException("근거 색인이 아직 준비되지 않았다.");
        }
        Index current = ensureIndex();

        float[] queryVector;
        try {
            queryVector = embedder.embed(query, EmbeddingTask.QUERY, null).values();
        } catch (RuntimeException e) {
            throw new KnowledgeBaseRetrievalException("질문 임베딩에 실패했다.", e);
        }
        if (queryVector.length != current.dimensions) {
            throw new KnowledgeBaseRetrievalException("임베딩 차원이 색인과 다르다.");
        }

        List<Scored> scored = new ArrayList<>();
        for (int i = 0; i < current.sections.size(); i++) {
            double score = cosine(queryVector, current.vectors.get(i));
            if (score >= memory.minScore()) {
                scored.add(new Scored(i, score));
            }
        }
        scored.sort(Comparator.comparingDouble(Scored::score).reversed().thenComparingInt(Scored::position));

        List<RetrievedChunk> result = new ArrayList<>();
        for (Scored s : scored.subList(0, Math.min(scored.size(), memory.maxResults()))) {
            ActionGuideSection section = current.sections.get(s.position);
            result.add(new RetrievedChunk(
                    section.text(),
                    SOURCE_URI_PREFIX + section.fileName(),
                    s.score,
                    section.title(),
                    section.sourceUrl()));
        }
        return result;
    }

    private boolean retryAllowed() {
        Instant failedAt = lastFailureAt;
        if (failedAt == null) {
            return true;
        }
        return !clock.instant().isBefore(failedAt.plus(memory.retryInterval()));
    }

    private Index ensureIndex() {
        Index current = index;
        if (current != null) {
            return current;
        }
        synchronized (buildLock) {
            if (index != null) {
                return index;
            }
            if (!retryAllowed()) {
                throw new KnowledgeBaseRetrievalException("근거 색인이 아직 준비되지 않았다.");
            }
            index = buildIndex();
            return index;
        }
    }

    private Index buildIndex() {
        long startedAt = System.nanoTime();
        try {
            List<float[]> vectors = new ArrayList<>(sections.size());
            int truncated = 0;
            for (ActionGuideSection section : sections) {
                String title = section.title() == null ? section.heading() : section.title() + " > " + section.heading();
                TextEmbedding embedding = embedder.embed(section.text(), EmbeddingTask.DOCUMENT, title);
                vectors.add(embedding.values());
                if (embedding.truncated()) {
                    truncated++;
                }
            }
            int dimensions = vectors.isEmpty() ? 0 : vectors.get(0).length;
            for (float[] vector : vectors) {
                if (vector.length != dimensions) {
                    throw new IllegalStateException("조각마다 임베딩 차원이 다르다.");
                }
            }
            lastFailureAt = null;
            long elapsedMs = Duration.ofNanos(System.nanoTime() - startedAt).toMillis();
            log.info("근거 색인 완료 chunks={} truncated={} elapsedMs={}", sections.size(), truncated, elapsedMs);
            return new Index(sections, vectors, dimensions);
        } catch (RuntimeException e) {
            lastFailureAt = clock.instant();
            log.warn("근거 색인 실패 cause={}", causeSummary(e));
            throw new KnowledgeBaseRetrievalException("근거 색인을 만들지 못했다.", e);
        }
    }

    private static String causeSummary(RuntimeException e) {
        if (e instanceof VertexAiException) {
            return e.getClass().getSimpleName() + ": " + e.getMessage();
        }
        return e.getClass().getSimpleName();
    }

    private static double cosine(float[] a, float[] b) {
        double dot = 0;
        double normA = 0;
        double normB = 0;
        for (int i = 0; i < a.length; i++) {
            dot += (double) a[i] * b[i];
            normA += (double) a[i] * a[i];
            normB += (double) b[i] * b[i];
        }
        if (normA == 0 || normB == 0) {
            return 0;
        }
        double score = dot / (Math.sqrt(normA) * Math.sqrt(normB));
        return Math.max(0.0, Math.min(1.0, score));
    }

    private record Index(List<ActionGuideSection> sections, List<float[]> vectors, int dimensions) {}

    private record Scored(int position, double score) {}
}
