package com.knuawsteam2.backend.qa;

import com.knuawsteam2.backend.global.retrieval.RetrievedChunk;
import java.util.List;

/** AWS 없이 로컬과 테스트에서 쓰는 생성기. 첫 조각의 첫 의미 있는 줄을 인용한다. */
public class FakeQaAnswerGenerator implements QaAnswerGenerator {

    private static final int MIN_QUOTE_LENGTH = 10;
    private static final String ANSWER = "지진이 나면 엘리베이터는 타지 않아요. 계단으로 내려가요.";

    private final int maxQuoteLength;

    public FakeQaAnswerGenerator(QaAiProperties properties) {
        this.maxQuoteLength = properties.maxQuoteLength();
    }

    @Override
    public QaDraft generate(String question, List<RetrievedChunk> chunks) {
        if (chunks == null || chunks.isEmpty() || chunks.get(0).text() == null) {
            return new QaDraft(false, "", List.of());
        }
        for (String line : chunks.get(0).text().split("\\R")) {
            String stripped = line.strip();
            if (stripped.replaceAll("[^\\p{L}\\p{N}]", "").length() >= MIN_QUOTE_LENGTH) {
                String quote = stripped.length() > maxQuoteLength ? stripped.substring(0, maxQuoteLength) : stripped;
                return new QaDraft(true, ANSWER, List.of(quote));
            }
        }
        return new QaDraft(false, "", List.of());
    }

    @Override
    public String name() {
        return "fake";
    }
}
