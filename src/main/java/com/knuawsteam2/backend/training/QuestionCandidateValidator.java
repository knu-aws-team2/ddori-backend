package com.knuawsteam2.backend.training;

import com.knuawsteam2.backend.global.retrieval.RetrievedChunk;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
    static final int MAX_SOURCE_ID_LENGTH = 100;

    /** 가운데점류, 불릿, 줄표. 소스에는 이스케이프로만 적는다. */
    static final String FORBIDDEN_CHARACTERS =
            "\u00B7\u318D\u2022\u2027\u30FB\u2014\u2015";

    /** 금지 문자가 없는 글자. 관리자가 입력한 레슨 제목처럼 아이에게 보이는 값의 @Pattern에 쓴다. */
    public static final String NO_FORBIDDEN_CHARACTERS_PATTERN = "[^" + FORBIDDEN_CHARACTERS + "]*";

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
        List<String> normalizedQuotes = new ArrayList<>();
        for (String quote : quotes) {
            String normalized = normalizeForMatch(quote);
            Optional<RejectionReason> quoteProblem = checkQuote(normalized);
            if (quoteProblem.isPresent()) {
                return QuestionCheckResult.rejected(quoteProblem.get());
            }
            normalizedQuotes.add(normalized);
        }
        List<RetrievedChunk> usable = safeChunks.stream().filter(c -> c != null && c.text() != null).toList();
        List<String> chunkTexts = usable.stream().map(c -> normalizeForMatch(c.text())).toList();
        // 인용문마다 (sourceUri -> 그 출처에서 찾은 가장 높은 점수). 출처가 null인 조각은 넣지 않는다.
        List<Map<String, Double>> perQuote = new ArrayList<>();
        for (String normalized : normalizedQuotes) {
            Map<String, Double> best = new HashMap<>();
            boolean foundAny = false;
            for (int i = 0; i < usable.size(); i++) {
                if (!chunkTexts.get(i).contains(normalized)) {
                    continue;
                }
                foundAny = true;
                RetrievedChunk chunk = usable.get(i);
                if (chunk.sourceUri() != null) {
                    best.merge(chunk.sourceUri(), chunk.score(), Math::max);
                }
            }
            if (!foundAny) {
                return QuestionCheckResult.rejected(RejectionReason.SOURCE_QUOTE_NOT_FOUND);
            }
            perQuote.add(best);
        }

        String uri = null;
        double score = 0;
        for (String candidateUri : perQuote.get(0).keySet()) {
            if (!perQuote.stream().allMatch(m -> m.containsKey(candidateUri))) {
                continue;
            }
            double candidateScore = perQuote.stream().mapToDouble(m -> m.get(candidateUri)).max().orElse(0);
            if (uri == null || candidateScore > score
                    || (candidateScore == score && candidateUri.compareTo(uri) < 0)) {
                uri = candidateUri;
                score = candidateScore;
            }
        }
        if (uri == null) {
            boolean anyKnown = perQuote.stream().anyMatch(m -> !m.isEmpty());
            return QuestionCheckResult.rejected(
                    anyKnown ? RejectionReason.MIXED_SOURCES : RejectionReason.SOURCE_UNKNOWN);
        }
        String sourceId = uri.substring(uri.lastIndexOf('/') + 1);
        if (sourceId.isBlank() || sourceId.codePointCount(0, sourceId.length()) > MAX_SOURCE_ID_LENGTH) {
            return QuestionCheckResult.rejected(RejectionReason.SOURCE_UNKNOWN);
        }
        QuestionCandidate candidate = new QuestionCandidate(
                question.type(),
                question.question(),
                // 순서 문제는 보기를 정답 순서로 둔다. 순열 여부는 checkContent 가 이미 확인했다.
                question.type() == QuestionType.ORDERING
                        ? List.copyOf(question.answer())
                        : List.copyOf(question.options()),
                List.copyOf(question.answer()),
                question.explanation(),
                sourceId,
                uri,
                // 인용 사이 구분은 줄바꿈이다. 인용 안의 줄바꿈은 공백으로 바꿔야 저장할 때 같은 개수로 나뉜다.
                String.join("\n", quotes.stream().map(QuestionCandidateValidator::toSingleLine).toList()),
                score);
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

    /**
     * 인용 한 개의 출처 정보 섞임과 최소 길이를 검사한다. 원문에 있는지는 부르는 쪽이 대조한다.
     * 생성(check)과 저장(QuestionSourceVerifier)이 같은 규칙을 쓰도록 이 메서드 하나로 모은다.
     *
     * @param normalized normalizeForMatch를 거친 인용
     */
    static Optional<RejectionReason> checkQuote(String normalized) {
        if (containsMetadata(normalized)) {
            return Optional.of(RejectionReason.SOURCE_QUOTE_METADATA);
        }
        if (normalized.codePointCount(0, normalized.length()) < MIN_QUOTE_LENGTH) {
            return Optional.of(RejectionReason.SOURCE_QUOTE_TOO_SHORT);
        }
        return Optional.empty();
    }

    /** 인용 안의 줄바꿈(원문 글머리표 여러 줄 등)을 공백 하나로 바꾼다. 공백을 지우고 대조하므로 대조 결과는 같다. */
    static String toSingleLine(String quote) {
        return quote.strip().replaceAll("\\s*\\R\\s*", " ");
    }

    /** NFC로 정규화하고 모든 공백을 없앤다. 인용문 대조와 중복 판정에 쓴다. */
    public static String normalizeForMatch(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFC).replaceAll("\\s+", "");
    }

    static boolean validQuoteCount(QuestionType type, List<String> quotes) {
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
