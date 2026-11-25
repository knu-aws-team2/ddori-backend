package com.knuawsteam2.backend.training;

import com.knuawsteam2.backend.global.aws.RetrievedChunk;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;

/** 생성된 문제 후보의 형식, 문구, 근거, 출처를 검사한다. */
@Component
public class QuestionCandidateValidator {

    static final int MAX_QUESTION_LENGTH = 50;
    static final int MAX_OPTION_LENGTH = 30;
    static final int MAX_EXPLANATION_LENGTH = 50;
    static final int MIN_QUOTE_LENGTH = 10;

    /** 가운데점류, 불릿, 줄표. 소스에는 이스케이프로만 적는다. */
    private static final String FORBIDDEN_CHARACTERS =
            "\u00B7\u318D\u2022\u2027\u30FB\u2014\u2015";

    private static final List<String> METADATA_WORDS =
            List.of("http", "source_url", "retrieved_at", "소관부서");

    public QuestionCheckResult check(GeneratedQuestion question, List<RetrievedChunk> chunks) {
        if (question == null) {
            return QuestionCheckResult.rejected(RejectionReason.INVALID_FORMAT);
        }
        List<String> quotes = question.sourceQuotes();
        if (!validQuoteCount(question.type(), quotes)) {
            return QuestionCheckResult.rejected(RejectionReason.INVALID_FORMAT);
        }
        Optional<RejectionReason> content = checkContent(
                question.type(), question.question(), question.options(), question.answer(), question.explanation());
        if (content.isPresent()) {
            return QuestionCheckResult.rejected(content.get());
        }

        List<RetrievedChunk> safeChunks = chunks == null ? List.of() : chunks;
        List<RetrievedChunk> found = new ArrayList<>();
        List<String> normalizedQuotes = new ArrayList<>();
        for (String quote : quotes) {
            String normalized = normalizeForMatch(quote);
            if (containsMetadata(normalized)) {
                return QuestionCheckResult.rejected(RejectionReason.SOURCE_QUOTE_METADATA);
            }
            if (normalized.codePointCount(0, normalized.length()) < MIN_QUOTE_LENGTH) {
                return QuestionCheckResult.rejected(RejectionReason.SOURCE_QUOTE_TOO_SHORT);
            }
            normalizedQuotes.add(normalized);
        }
        for (String normalized : normalizedQuotes) {
            Optional<RetrievedChunk> best = safeChunks.stream()
                    .filter(c -> c != null && c.text() != null && normalizeForMatch(c.text()).contains(normalized))
                    .max(Comparator.comparingDouble(RetrievedChunk::score));
            if (best.isEmpty()) {
                return QuestionCheckResult.rejected(RejectionReason.SOURCE_QUOTE_NOT_FOUND);
            }
            found.add(best.get());
        }

        if (found.stream().anyMatch(c -> c.sourceUri() == null)) {
            return QuestionCheckResult.rejected(RejectionReason.SOURCE_UNKNOWN);
        }
        Set<String> uris = new HashSet<>();
        found.forEach(c -> uris.add(c.sourceUri()));
        if (uris.size() > 1) {
            return QuestionCheckResult.rejected(RejectionReason.MIXED_SOURCES);
        }
        RetrievedChunk top = found.stream().max(Comparator.comparingDouble(RetrievedChunk::score)).get();
        String uri = top.sourceUri();
        QuestionCandidate candidate = new QuestionCandidate(
                question.type(),
                question.question(),
                List.copyOf(question.options()),
                List.copyOf(question.answer()),
                question.explanation(),
                uri.substring(uri.lastIndexOf('/') + 1),
                uri,
                String.join("\n", quotes),
                top.score());
        return QuestionCheckResult.accepted(candidate);
    }

    /** 근거 없이 형식, 금지 문자, 한글, 길이만 검사한다. */
    public Optional<RejectionReason> checkContent(
            QuestionType type, String question, List<String> options, List<String> answer, String explanation) {
        if (!validFormat(type, question, options, answer, explanation)) {
            return Optional.of(RejectionReason.INVALID_FORMAT);
        }
        List<String> texts = new ArrayList<>();
        texts.add(question);
        texts.addAll(options);
        texts.add(explanation);
        for (String text : texts) {
            if (text.codePoints().anyMatch(cp -> FORBIDDEN_CHARACTERS.indexOf(cp) >= 0)) {
                return Optional.of(RejectionReason.FORBIDDEN_CHARACTER);
            }
        }
        if (question.codePoints().noneMatch(QuestionCandidateValidator::isHangul)) {
            return Optional.of(RejectionReason.NO_HANGUL);
        }
        if (length(question) > MAX_QUESTION_LENGTH
                || length(explanation) > MAX_EXPLANATION_LENGTH
                || options.stream().anyMatch(o -> length(o) > MAX_OPTION_LENGTH)) {
            return Optional.of(RejectionReason.TOO_LONG);
        }
        return Optional.empty();
    }

    /** NFC로 정규화하고 모든 공백을 없앤다. 인용문 대조와 중복 판정에 쓴다. */
    public static String normalizeForMatch(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFC).replaceAll("\\s+", "");
    }

    private static boolean validQuoteCount(QuestionType type, List<String> quotes) {
        if (type == null || quotes == null || quotes.isEmpty() || quotes.stream().anyMatch(q -> q == null)) {
            return false;
        }
        int max = type == QuestionType.ORDERING ? 3 : 1;
        return quotes.size() <= max;
    }

    private static boolean validFormat(
            QuestionType type, String question, List<String> options, List<String> answer, String explanation) {
        if (type == null || question == null || question.isBlank() || explanation == null || explanation.isBlank()
                || options == null || options.isEmpty() || answer == null || answer.isEmpty()
                || options.stream().anyMatch(o -> o == null || o.isBlank())
                || answer.stream().anyMatch(a -> a == null)) {
            return false;
        }
        Set<String> optionSet = new HashSet<>(options);
        if (optionSet.size() != options.size()) {
            return false;
        }
        return switch (type) {
            case OX -> options.equals(List.of("O", "X")) && answer.size() == 1 && optionSet.containsAll(answer);
            case MULTIPLE_CHOICE -> options.size() == 3 && answer.size() == 1 && optionSet.containsAll(answer);
            case ORDERING -> (options.size() == 3 || options.size() == 4)
                    && answer.size() == options.size()
                    && new HashSet<>(answer).equals(optionSet);
        };
    }

    private static boolean containsMetadata(String normalized) {
        String lower = normalized.toLowerCase(Locale.ROOT);
        return METADATA_WORDS.stream().anyMatch(lower::contains);
    }

    private static boolean isHangul(int cp) {
        Character.UnicodeScript script = Character.UnicodeScript.of(cp);
        return script == Character.UnicodeScript.HANGUL;
    }

    private static int length(String s) {
        return s.codePointCount(0, s.length());
    }
}
