package com.knuawsteam2.backend.qa;

import com.knuawsteam2.backend.global.retrieval.ActionGuideCatalog;
import com.knuawsteam2.backend.global.retrieval.RetrievedChunk;
import com.knuawsteam2.backend.training.QuestionCandidateValidator;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;

/** 모델의 답과 인용을 검증하고, 검색된 원문에서 실제로 찾은 인용만 출처별로 묶는다. */
@Component
public class QaEvidenceSelector {

    public record Result(QaResponse response, NotGroundedReason reason, int droppedByCap) {}

    private static final int MIN_QUOTE_LENGTH = 10;

    private static final String FORBIDDEN_CHARACTERS = "\u00B7\u318D\u2022\u2027\u30FB\u2014\u2015";

    private static final List<String> METADATA_WORDS = List.of("http", "source_url", "retrieved_at", "소관부서");

    private record Candidate(String display, String normalized, String title, String fileName, String sourceUrl) {}

    private final QaAiProperties properties;
    private final ActionGuideCatalog catalog;

    public QaEvidenceSelector(QaAiProperties properties, ActionGuideCatalog catalog) {
        this.properties = properties;
        this.catalog = catalog;
    }

    public Result select(QaDraft draft, List<RetrievedChunk> chunks) {
        if (!draft.grounded()) {
            return failure(NotGroundedReason.MODEL_NOT_GROUNDED);
        }
        if (!validAnswer(draft.answer())) {
            return failure(NotGroundedReason.INVALID_ANSWER);
        }
        List<String> normalizedChunks = chunks.stream()
                .map(c -> QuestionCandidateValidator.normalizeForMatch(c.text() == null ? "" : c.text()))
                .toList();

        List<Candidate> candidates = new ArrayList<>();
        if (draft.quotes() != null) {
            for (String raw : draft.quotes()) {
                Candidate candidate = toCandidate(raw, chunks, normalizedChunks);
                if (candidate != null) {
                    addDeduplicated(candidates, candidate);
                }
            }
        }

        Map<String, QaSource> bySource = new LinkedHashMap<>();
        Map<String, List<String>> quotesByFile = new LinkedHashMap<>();
        int total = 0;
        int droppedByCap = 0;
        for (Candidate c : candidates) {
            if (total >= properties.maxQuotes()) {
                droppedByCap++;
                continue;
            }
            List<String> quotes = quotesByFile.computeIfAbsent(c.fileName(), k -> new ArrayList<>());
            if (quotes.size() >= properties.maxQuotesPerSource()) {
                droppedByCap++;
                continue;
            }
            quotes.add(c.display());
            bySource.putIfAbsent(c.fileName(), new QaSource(c.title(), c.fileName(), c.sourceUrl(), quotes));
            total++;
        }
        if (total == 0) {
            return failure(NotGroundedReason.NO_VALID_QUOTE);
        }
        return new Result(
                new QaResponse(draft.answer().strip(), true, List.copyOf(bySource.values())), null, droppedByCap);
    }

    private static Result failure(NotGroundedReason reason) {
        return new Result(QaResponse.notGrounded(), reason, 0);
    }

    private boolean validAnswer(String answer) {
        if (answer == null || answer.isBlank()) {
            return false;
        }
        if (answer.codePoints().noneMatch(cp -> Character.UnicodeScript.of(cp) == Character.UnicodeScript.HANGUL)) {
            return false;
        }
        if (answer.strip().codePointCount(0, answer.strip().length()) > properties.maxAnswerLength()) {
            return false;
        }
        return answer.codePoints().noneMatch(cp -> FORBIDDEN_CHARACTERS.indexOf(cp) >= 0);
    }

    private Candidate toCandidate(String raw, List<RetrievedChunk> chunks, List<String> normalizedChunks) {
        if (raw == null) {
            return null;
        }
        String display = clean(raw);
        int length = display.codePointCount(0, display.length());
        if (length < MIN_QUOTE_LENGTH || length > properties.maxQuoteLength()) {
            return null;
        }
        String lower = display.toLowerCase(Locale.ROOT);
        if (METADATA_WORDS.stream().anyMatch(lower::contains)) {
            return null;
        }
        String normalized = QuestionCandidateValidator.normalizeForMatch(display);
        int best = -1;
        for (int i = 0; i < chunks.size(); i++) {
            if (normalizedChunks.get(i).contains(normalized)
                    && (best < 0 || chunks.get(i).score() > chunks.get(best).score())) {
                best = i;
            }
        }
        if (best < 0) {
            return null;
        }
        RetrievedChunk chunk = chunks.get(best);
        String fileName = fileNameOf(chunk.sourceUri());
        String title = chunk.sourceTitle();
        String sourceUrl = chunk.sourceUrl();
        if (title == null || sourceUrl == null) {
            ActionGuideCatalog.Source source = catalog.find(fileName).orElse(null);
            if (source == null) {
                return null;
            }
            title = source.title();
            sourceUrl = source.sourceUrl();
        }
        return new Candidate(display, normalized, title, fileName, sourceUrl);
    }

    private static String clean(String raw) {
        List<String> lines = new ArrayList<>();
        for (String line : raw.split("\\R")) {
            lines.add(line.replaceFirst("^[\\s\\-#>*]+", ""));
        }
        return String.join(" ", lines).replaceAll("\\s+", " ").strip();
    }

    private static String fileNameOf(String sourceUri) {
        if (sourceUri == null) {
            return "";
        }
        return sourceUri.substring(sourceUri.lastIndexOf('/') + 1);
    }

    /** 같거나 한쪽이 다른 쪽에 포함되면 긴 쪽 하나만 남기고, 먼저 나온 자리를 유지한다. */
    private static void addDeduplicated(List<Candidate> candidates, Candidate added) {
        for (int i = 0; i < candidates.size(); i++) {
            Candidate existing = candidates.get(i);
            if (existing.normalized().contains(added.normalized())) {
                return;
            }
            if (added.normalized().contains(existing.normalized())) {
                candidates.set(i, added);
                candidates.removeIf(c -> c != added && added.normalized().contains(c.normalized()));
                return;
            }
        }
        candidates.add(added);
    }
}
