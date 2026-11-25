package com.knuawsteam2.backend.alert;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * 변환 결과가 원문에 없는 내용을 지어내지 않았는지 검사한다. 어긋나면 {@link EasyMessageConversionException}.
 */
@Component
public class EasyMessageValidator {

    private static final int MAX_SENTENCE_LENGTH = 100;
    private static final int MAX_SENTENCE_MARKS = 3;
    private static final int MAX_TERMS = 5;
    private static final int MAX_WORD_LENGTH = 20;
    private static final int MAX_MEANING_LENGTH = 40;

    private static final Pattern NUMBER = Pattern.compile("\\d+(\\.\\d+)?");
    private static final Pattern PHONE = Pattern.compile("\\d{2,4}-\\d{3,4}-\\d{4}");
    private static final Pattern HANGUL = Pattern.compile("[가-힣]");
    private static final String STAY_INSIDE_TAIL =
            "(?=(?:나가지|가지)\\s*(?:마|말|않아|않고|않기|않도록)|나가면\\s*안\\s*돼|나가는\\s*것도\\s*하지\\s*않)";
    private static final Pattern OUTSIDE_NEGATION = Pattern.compile("밖으로\\s*" + STAY_INSIDE_TAIL);
    // 쉬운 말 문장이 "밖에 나가지 마"라고 하는 부분
    private static final Pattern TELLS_TO_STAY_INSIDE = Pattern.compile("밖(?:으로|에는|에)?\\s*" + STAY_INSIDE_TAIL);
    // 원문이 밖으로 나가라고 하는지, 나가지 말라고 하는지. 쉬운 말 문장은 원문과 같은 방향이어야 한다.
    private static final Pattern ORIGINAL_GO_OUTSIDE = Pattern.compile("(야외|실외|밖)(으로|에서)?\\s*대피");
    private static final Pattern ORIGINAL_STAY_INSIDE = Pattern.compile(
            "(외출|야외\\s*활동|실외\\s*활동|바깥\\s*활동|외부\\s*활동)[^.,/]{0,6}(자제|금지|삼가|제한)"
                    + "|실내\\s*(대기|머물)|밖(으로)?\\s*나가지\\s*마");
    private static final List<String> ACTION_KEYWORDS = List.of(
            "대피", "대피소", "신고", "119", "112", "엘리베이터", "계단", "책상", "탁자",
            "가스", "전기", "창문", "높은 곳", "지하", "밖으로", "실내");

    // 쉬운 말로 바꾸면 글자가 달라지는 행동 키워드. 원문에 같은 뜻의 말이 있으면 새 행동으로 보지 않는다.
    // 예: 원문 "야외 대피"를 "밖으로 대피해요"로 바꾼 경우
    private static final Map<String, Pattern> SAME_MEANING = Map.of(
            "밖으로", Pattern.compile("(야외|실외|밖)으?로?\\s*대피"));

    private static boolean hasSameMeaningInOriginal(String original, String keyword) {
        Pattern pattern = SAME_MEANING.get(keyword);
        return pattern != null && pattern.matcher(original).find();
    }

    public void validate(String originalMessage, EasyMessage output) {
        if (output == null) {
            throw reject("변환 결과가 없다");
        }
        String original = normalize(originalMessage);
        validateSentence(original, output.sentence());
        validateTerms(original, output.terms());
    }

    private void validateSentence(String original, String rawSentence) {
        String sentence = normalize(rawSentence);
        if (sentence.isEmpty()) {
            throw reject("문장이 비어 있다");
        }
        if (sentence.codePointCount(0, sentence.length()) > MAX_SENTENCE_LENGTH) {
            throw reject("문장이 너무 길다");
        }
        if (!HANGUL.matcher(sentence).find()) {
            throw reject("문장에 한글이 없다");
        }
        if (countSentenceMarks(sentence) > MAX_SENTENCE_MARKS) {
            throw reject("문장 끝 기호가 너무 많다");
        }
        validateNumbers(original, sentence);
        if (containsNew(original, sentence, "http") || containsNew(original, sentence, "www.")) {
            throw reject("원문에 없는 주소가 있다");
        }
        Matcher phone = PHONE.matcher(sentence);
        while (phone.find()) {
            if (!original.contains(phone.group())) {
                throw reject("원문에 없는 전화번호가 있다");
            }
        }
        // "밖에 나가지 마"는 원문이 나가지 말라고 할 때만 허용한다. 원문이 밖으로 대피하라거나
        // 방향이 없으면 반대 지시이거나 지어낸 안내다. Guardrail 근거 검사는 이 반대 지시를 못 잡는다.
        boolean originalGoOutside = ORIGINAL_GO_OUTSIDE.matcher(original).find();
        boolean originalStayInside = ORIGINAL_STAY_INSIDE.matcher(original).find();
        if (TELLS_TO_STAY_INSIDE.matcher(sentence).find() && !originalStayInside) {
            throw reject(originalGoOutside ? "원문과 반대로 밖에 나가지 말라고 한다" : "원문에 없는 외출 금지 안내가 있다");
        }
        // "밖으로 나가지 말고" 같은 부정 표현은 새 행동을 시키는 말이 아니므로 검사에서 뺀다.
        String actionText = OUTSIDE_NEGATION.matcher(sentence).replaceAll("");
        if (originalStayInside && !originalGoOutside && actionText.contains("밖으로")) {
            throw reject("원문과 반대로 밖으로 나가라고 한다");
        }
        for (String keyword : ACTION_KEYWORDS) {
            if (hasSameMeaningInOriginal(original, keyword)) {
                continue;
            }
            if (containsNew(original, actionText, keyword)) {
                throw reject("원문에 없는 행동 안내가 있다: " + keyword);
            }
        }
    }

    private void validateTerms(String original, List<Term> terms) {
        if (terms == null) {
            throw reject("단어 목록이 없다");
        }
        if (terms.size() > MAX_TERMS) {
            throw reject("단어가 너무 많다");
        }
        Set<String> seen = new HashSet<>();
        for (Term term : terms) {
            if (term == null) {
                throw reject("단어가 비어 있다");
            }
            String word = normalize(term.word());
            String meaning = normalize(term.meaning());
            if (word.isEmpty() || word.codePointCount(0, word.length()) > MAX_WORD_LENGTH) {
                throw reject("단어 길이가 맞지 않는다");
            }
            if (!original.contains(word)) {
                throw reject("원문에 없는 단어다: " + word);
            }
            if (!seen.add(word)) {
                throw reject("단어가 중복된다: " + word);
            }
            if (meaning.isEmpty() || meaning.codePointCount(0, meaning.length()) > MAX_MEANING_LENGTH) {
                throw reject("뜻 길이가 맞지 않는다");
            }
            validateNumbers(original, meaning);
        }
    }

    private void validateNumbers(String original, String text) {
        Matcher matcher = NUMBER.matcher(text);
        while (matcher.find()) {
            if (!original.contains(matcher.group())) {
                throw reject("원문에 없는 숫자가 있다: " + matcher.group());
            }
        }
    }

    private boolean containsNew(String original, String text, String token) {
        // 주소 검사가 대소문자에 속지 않도록 양쪽을 소문자로 맞춰 비교한다.
        String lowerToken = token.toLowerCase(Locale.ROOT);
        return text.toLowerCase(Locale.ROOT).contains(lowerToken)
                && !original.toLowerCase(Locale.ROOT).contains(lowerToken);
    }

    /** 문장 끝 기호 수. 숫자 사이의 소수점(3.5)은 세지 않는다. */
    private int countSentenceMarks(String sentence) {
        int count = 0;
        for (int i = 0; i < sentence.length(); i++) {
            char c = sentence.charAt(i);
            if (c == '!' || c == '?') {
                count++;
            } else if (c == '.' && !isDecimalPoint(sentence, i)) {
                count++;
            }
        }
        return count;
    }

    private boolean isDecimalPoint(String text, int index) {
        return index > 0 && index < text.length() - 1
                && Character.isDigit(text.charAt(index - 1))
                && Character.isDigit(text.charAt(index + 1));
    }

    private String normalize(String text) {
        return text == null ? "" : text.replaceAll("\\s+", " ").trim();
    }

    private EasyMessageConversionException reject(String reason) {
        return new EasyMessageConversionException("출력 검사 실패: " + reason);
    }
}
