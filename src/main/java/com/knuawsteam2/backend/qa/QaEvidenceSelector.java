package com.knuawsteam2.backend.qa;

import com.knuawsteam2.backend.global.retrieval.ActionGuideCatalog;
import com.knuawsteam2.backend.global.retrieval.RetrievedChunk;
import com.knuawsteam2.backend.training.QuestionCandidateValidator;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** 모델의 답과 인용을 검증하고, 검색된 원문에서 실제로 찾은 인용만 출처별로 묶는다. */
@Component
public class QaEvidenceSelector {

    public record Result(
            QaResponse response, NotGroundedReason reason, int droppedByCap, List<RetrievedChunk> selectedChunks) {}

    private static final int MIN_QUOTE_LENGTH = 10;

    private static final String FORBIDDEN_CHARACTERS = "\u00B7\u318D\u2022\u2027\u30FB\u2014\u2015";

    private static final List<String> METADATA_WORDS = List.of("http", "source_url", "retrieved_at", "소관부서");

    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    /** 공백을 뺀 NFC 글자 하나가 원문 text 의 어느 구간에서 왔는지 starts, ends 로 기억한다. */
    private record ChunkIndex(String normalized, String text, int[] starts, int[] ends) {}

    private record Candidate(
            String display, String normalized, String title, String fileName, String sourceUrl, int chunkIndex) {}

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
        List<ChunkIndex> indexes = chunks.stream().map(c -> index(c.text() == null ? "" : c.text())).toList();

        List<Candidate> candidates = new ArrayList<>();
        if (draft.quotes() != null) {
            for (String raw : draft.quotes()) {
                Candidate candidate = toCandidate(raw, chunks, indexes);
                if (candidate != null) {
                    addDeduplicated(candidates, candidate);
                }
            }
        }

        Map<String, QaSource> bySource = new LinkedHashMap<>();
        Map<String, List<String>> quotesByFile = new LinkedHashMap<>();
        Set<Integer> selectedChunkIndexes = new LinkedHashSet<>();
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
            selectedChunkIndexes.add(c.chunkIndex());
            total++;
        }
        if (total == 0) {
            return failure(NotGroundedReason.NO_VALID_QUOTE);
        }
        List<RetrievedChunk> selectedChunks = selectedChunkIndexes.stream().map(chunks::get).toList();
        return new Result(
                new QaResponse(draft.answer().strip(), true, List.copyOf(bySource.values())),
                null,
                droppedByCap,
                selectedChunks);
    }

    private static Result failure(NotGroundedReason reason) {
        return new Result(QaResponse.notGrounded(), reason, 0, List.of());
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

    private Candidate toCandidate(String raw, List<RetrievedChunk> chunks, List<ChunkIndex> indexes) {
        if (raw == null) {
            return null;
        }
        String normalized = QuestionCandidateValidator.normalizeForMatch(clean(raw));
        if (normalized.isEmpty()) {
            return null;
        }
        int best = -1;
        for (int i = 0; i < chunks.size(); i++) {
            if (indexes.get(i).normalized().contains(normalized)
                    && (best < 0 || chunks.get(i).score() > chunks.get(best).score())) {
                best = i;
            }
        }
        if (best < 0) {
            return null;
        }
        // 모델이 준 글자 모양이 아니라 검색된 원문의 글자 모양을 보여 준다.
        String display = originalText(indexes.get(best), normalized);
        // 최소 길이는 훈련 검증기처럼 공백을 뺀 글자로, 최대 길이는 화면에 보이는 글자로 센다.
        int minLength = normalized.codePointCount(0, normalized.length());
        int displayLength = display.codePointCount(0, display.length());
        if (minLength < MIN_QUOTE_LENGTH || displayLength > properties.maxQuoteLength()) {
            return null;
        }
        String lower = display.toLowerCase(Locale.ROOT);
        if (METADATA_WORDS.stream().anyMatch(lower::contains)) {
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
        return new Candidate(display, normalized, title, fileName, sourceUrl, best);
    }

    private static boolean isSpace(String text, int i) {
        return WHITESPACE.matcher(text.substring(i, i + 1)).matches();
    }

    private static ChunkIndex index(String text) {
        StringBuilder normalized = new StringBuilder();
        int[] starts = new int[text.length() * 2 + 1];
        int[] ends = new int[starts.length];
        int count = 0;
        int i = 0;
        while (i < text.length()) {
            if (isSpace(text, i)) {
                i++;
                continue;
            }
            int segmentStart = i;
            while (i < text.length() && !isSpace(text, i)) {
                i++;
            }
            String segment = text.substring(segmentStart, i);
            String nfc = Normalizer.normalize(segment, Normalizer.Form.NFC);
            boolean oneToOne = nfc.length() == segment.length();
            for (int k = 0; k < nfc.length(); k++) {
                int from = oneToOne ? segmentStart + k : segmentStart;
                int to = oneToOne ? segmentStart + k + 1 : i;
                if (count >= starts.length) {
                    starts = Arrays.copyOf(starts, starts.length * 2);
                    ends = Arrays.copyOf(ends, ends.length * 2);
                }
                starts[count] = from;
                ends[count] = to;
                count++;
            }
            normalized.append(nfc);
        }
        return new ChunkIndex(normalized.toString(), text, starts, ends);
    }

    /** 공백을 뺀 인용이 든 자리의 원문을 잘라, 줄바꿈과 연속 공백을 한 칸으로 줄인다. */
    private static String originalText(ChunkIndex index, String normalizedQuote) {
        int at = index.normalized().indexOf(normalizedQuote);
        int from = index.starts()[at];
        int to = index.ends()[at + normalizedQuote.length() - 1];
        return WHITESPACE.matcher(index.text().substring(from, to)).replaceAll(" ").strip();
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
