package com.knuawsteam2.backend.training;

import com.knuawsteam2.backend.global.retrieval.RetrievedChunk;
import java.util.ArrayList;
import java.util.List;

/** AWS 없이 로컬과 테스트에서 쓰는 생성기. 첫 조각의 첫 문장을 인용문으로 쓴다. */
public class FakeQuestionGenerator implements QuestionGenerator {

    private static final int MIN_QUOTE_LENGTH = 10;

    @Override
    public List<GeneratedQuestion> generate(String topic, QuestionCounts counts, List<RetrievedChunk> chunks) {
        String quote = firstSentence(chunks);
        if (quote == null) {
            return List.of();
        }
        List<GeneratedQuestion> result = new ArrayList<>();
        for (int i = 1; i <= counts.ox(); i++) {
            result.add(new GeneratedQuestion(
                    QuestionType.OX, "지진이 나면 탁자 아래로 들어가요 " + i,
                    List.of("O", "X"), List.of("O"), "몸을 지키는 것이 먼저예요.", List.of(quote)));
        }
        for (int i = 1; i <= counts.multipleChoice(); i++) {
            result.add(new GeneratedQuestion(
                    QuestionType.MULTIPLE_CHOICE, "흔들릴 때 어디로 들어갈까요 " + i,
                    List.of("탁자 아래", "엘리베이터", "베란다"), List.of("탁자 아래"),
                    "탁자 아래에서 몸을 지켜요.", List.of(quote)));
        }
        for (int i = 1; i <= counts.ordering(); i++) {
            List<String> steps = List.of("탁자 아래로 들어가요", "흔들림이 멈추면 나와요", "운동장으로 대피해요");
            result.add(new GeneratedQuestion(
                    QuestionType.ORDERING, "지진이 나면 어떤 순서로 할까요 " + i,
                    steps, steps, "순서대로 움직여요.", List.of(quote)));
        }
        return result;
    }

    @Override
    public String name() {
        return "fake";
    }

    private static String firstSentence(List<RetrievedChunk> chunks) {
        if (chunks == null) {
            return null;
        }
        for (RetrievedChunk chunk : chunks) {
            if (chunk.text() == null) {
                continue;
            }
            String text = chunk.text();
            int start = 0;
            int end;
            while ((end = text.indexOf('.', start)) >= 0) {
                String sentence = text.substring(start, end + 1).strip();
                if (sentence.replaceAll("\\s", "").length() >= MIN_QUOTE_LENGTH) {
                    return sentence;
                }
                start = end + 1;
            }
        }
        return null;
    }
}
