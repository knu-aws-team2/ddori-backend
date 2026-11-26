package com.knuawsteam2.backend.training;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.knuawsteam2.backend.global.retrieval.RetrievedChunk;
import java.util.List;
import org.junit.jupiter.api.Test;

class QuestionCandidateValidatorTest {

    private static final String TEXT =
            "흔들리는 동안은 탁자 아래로 들어가 몸을 보호하고, 탁자 다리를 꼭 잡습니다. 흔들림이 멈추면 전기와 가스를 차단하고,문을 열어 출구를 확보합니다.";
    private static final String QUOTE = "흔들리는 동안은 탁자 아래로 들어가 몸을 보호하고";
    private static final String QUOTE2 = "탁자 다리를 꼭 잡습니다";
    private static final String QUOTE3 = "전기와 가스를 차단하고";
    private static final RetrievedChunk CHUNK =
            new RetrievedChunk(TEXT, "s3://bucket/guides/earthquake.md", 0.88);

    private final QuestionCandidateValidator validator = new QuestionCandidateValidator();

    private static GeneratedQuestion ox() {
        return new GeneratedQuestion(
                QuestionType.OX, "흔들릴 때 탁자 아래로 들어가요", List.of("O", "X"), List.of("O"), "몸을 보호해요", List.of(QUOTE));
    }

    private static GeneratedQuestion mc() {
        return new GeneratedQuestion(
                QuestionType.MULTIPLE_CHOICE,
                "흔들릴 때 어디로 들어갈까요",
                List.of("탁자 아래", "창문 옆", "문 앞"),
                List.of("탁자 아래"),
                "몸을 보호해요",
                List.of(QUOTE));
    }

    private static GeneratedQuestion ordering(List<String> quotes) {
        return new GeneratedQuestion(
                QuestionType.ORDERING,
                "순서대로 놓아 보세요",
                List.of("몸 보호", "다리 잡기", "가스 차단"),
                List.of("몸 보호", "다리 잡기", "가스 차단"),
                "차례대로 해요",
                quotes);
    }

    private QuestionCheckResult check(GeneratedQuestion q, RetrievedChunk... chunks) {
        return validator.check(q, List.of(chunks));
    }

    private static GeneratedQuestion withQuestion(String question) {
        GeneratedQuestion q = mc();
        return new GeneratedQuestion(q.type(), question, q.options(), q.answer(), q.explanation(), q.sourceQuotes());
    }

    private static GeneratedQuestion withExplanation(String explanation) {
        GeneratedQuestion q = mc();
        return new GeneratedQuestion(q.type(), q.question(), q.options(), q.answer(), explanation, q.sourceQuotes());
    }

    private static GeneratedQuestion withQuotes(GeneratedQuestion q, List<String> quotes) {
        return new GeneratedQuestion(q.type(), q.question(), q.options(), q.answer(), q.explanation(), quotes);
    }

    private static GeneratedQuestion withOptions(GeneratedQuestion q, List<String> options, List<String> answer) {
        return new GeneratedQuestion(q.type(), q.question(), options, answer, q.explanation(), q.sourceQuotes());
    }

    @Test
    void 정상_세_유형은_통과한다() {
        assertThat(check(ox(), CHUNK).isAccepted()).isTrue();
        assertThat(check(mc(), CHUNK).isAccepted()).isTrue();
        assertThat(check(ordering(List.of(QUOTE, QUOTE2, QUOTE3)), CHUNK).isAccepted()).isTrue();
    }

    @Test
    void OX_보기가_O_X가_아니면_형식_오류다() {
        GeneratedQuestion q = withOptions(ox(), List.of("예", "아니오"), List.of("예"));
        assertThat(check(q, CHUNK).reason()).isEqualTo(RejectionReason.INVALID_FORMAT);
    }

    @Test
    void OX_정답이_두_개면_형식_오류다() {
        GeneratedQuestion q = withOptions(ox(), List.of("O", "X"), List.of("O", "X"));
        assertThat(check(q, CHUNK).reason()).isEqualTo(RejectionReason.INVALID_FORMAT);
    }

    @Test
    void 객관식_보기_개수가_2개나_4개면_형식_오류다() {
        assertThat(check(withOptions(mc(), List.of("탁자 아래", "창문 옆"), List.of("탁자 아래")), CHUNK).reason())
                .isEqualTo(RejectionReason.INVALID_FORMAT);
        assertThat(check(withOptions(mc(), List.of("탁자 아래", "창문 옆", "문 앞", "계단"), List.of("탁자 아래")), CHUNK).reason())
                .isEqualTo(RejectionReason.INVALID_FORMAT);
    }

    @Test
    void 객관식_보기가_중복이거나_정답이_보기에_없으면_형식_오류다() {
        assertThat(check(withOptions(mc(), List.of("탁자 아래", "탁자 아래", "문 앞"), List.of("탁자 아래")), CHUNK).reason())
                .isEqualTo(RejectionReason.INVALID_FORMAT);
        assertThat(check(withOptions(mc(), List.of("탁자 아래", "창문 옆", "문 앞"), List.of("계단")), CHUNK).reason())
                .isEqualTo(RejectionReason.INVALID_FORMAT);
    }

    @Test
    void 순서_보기_개수가_2개나_5개면_형식_오류다() {
        GeneratedQuestion base = ordering(List.of(QUOTE));
        assertThat(check(withOptions(base, List.of("가", "나"), List.of("가", "나")), CHUNK).reason())
                .isEqualTo(RejectionReason.INVALID_FORMAT);
        List<String> five = List.of("가", "나", "다", "라", "마");
        assertThat(check(withOptions(base, five, five), CHUNK).reason()).isEqualTo(RejectionReason.INVALID_FORMAT);
    }

    @Test
    void 순서_보기가_중복이거나_정답이_순열이_아니면_형식_오류다() {
        GeneratedQuestion base = ordering(List.of(QUOTE));
        assertThat(check(withOptions(base, List.of("가", "가", "다"), List.of("가", "가", "다")), CHUNK).reason())
                .isEqualTo(RejectionReason.INVALID_FORMAT);
        assertThat(check(withOptions(base, List.of("가", "나", "다"), List.of("가", "나", "라")), CHUNK).reason())
                .isEqualTo(RejectionReason.INVALID_FORMAT);
        assertThat(check(withOptions(base, List.of("가", "나", "다"), List.of("가", "나")), CHUNK).reason())
                .isEqualTo(RejectionReason.INVALID_FORMAT);
    }

    @Test
    void null이거나_빈_필드는_예외_없이_형식_오류다() {
        GeneratedQuestion q = mc();
        assertThat(check(new GeneratedQuestion(null, q.question(), q.options(), q.answer(), q.explanation(), q.sourceQuotes()), CHUNK).reason())
                .isEqualTo(RejectionReason.INVALID_FORMAT);
        assertThat(check(new GeneratedQuestion(q.type(), null, q.options(), q.answer(), q.explanation(), q.sourceQuotes()), CHUNK).reason())
                .isEqualTo(RejectionReason.INVALID_FORMAT);
        assertThat(check(new GeneratedQuestion(q.type(), q.question(), null, q.answer(), q.explanation(), q.sourceQuotes()), CHUNK).reason())
                .isEqualTo(RejectionReason.INVALID_FORMAT);
        assertThat(check(new GeneratedQuestion(q.type(), q.question(), q.options(), null, q.explanation(), q.sourceQuotes()), CHUNK).reason())
                .isEqualTo(RejectionReason.INVALID_FORMAT);
        assertThat(check(new GeneratedQuestion(q.type(), q.question(), q.options(), q.answer(), null, q.sourceQuotes()), CHUNK).reason())
                .isEqualTo(RejectionReason.INVALID_FORMAT);
        assertThat(check(withQuotes(q, null), CHUNK).reason()).isEqualTo(RejectionReason.INVALID_FORMAT);
        assertThat(check(withQuotes(q, List.of()), CHUNK).reason()).isEqualTo(RejectionReason.INVALID_FORMAT);
        assertThat(check(withOptions(q, List.of(), List.of()), CHUNK).reason()).isEqualTo(RejectionReason.INVALID_FORMAT);
    }

    @Test
    void 인용문_개수가_유형에_맞지_않으면_형식_오류다() {
        assertThat(check(withQuotes(ox(), List.of(QUOTE, QUOTE2)), CHUNK).reason())
                .isEqualTo(RejectionReason.INVALID_FORMAT);
        assertThat(check(ordering(List.of(QUOTE, QUOTE2, QUOTE3, "흔들림이 멈추면 전기와")), CHUNK).reason())
                .isEqualTo(RejectionReason.INVALID_FORMAT);
    }

    @Test
    void 금지_문자는_문제_보기_해설에서_거절한다() {
        assertThat(check(withQuestion("흔들릴 때\u00B7어디로 갈까요"), CHUNK).reason())
                .isEqualTo(RejectionReason.FORBIDDEN_CHARACTER);
        assertThat(check(withOptions(mc(), List.of("탁자\u318D아래", "창문 옆", "문 앞"), List.of("창문 옆")), CHUNK).reason())
                .isEqualTo(RejectionReason.FORBIDDEN_CHARACTER);
        assertThat(check(withExplanation("몸을\u2014보호해요"), CHUNK).reason())
                .isEqualTo(RejectionReason.FORBIDDEN_CHARACTER);
    }

    @Test
    void 금지_문자는_인용문에는_검사하지_않는다() {
        String text = "탁자 아래로 들어가\u00B7몸을 보호합니다";
        GeneratedQuestion q = withQuotes(mc(), List.of("탁자 아래로 들어가\u00B7몸을 보호합니다"));
        assertThat(check(q, new RetrievedChunk(text, "s3://b/a.md", 0.5)).isAccepted()).isTrue();
    }

    @Test
    void 한글이_없는_문제는_거절한다() {
        assertThat(check(withQuestion("Where to go?"), CHUNK).reason()).isEqualTo(RejectionReason.NO_HANGUL);
    }

    @Test
    void 길이_한도를_넘으면_거절하고_한도_안이면_통과한다() {
        assertThat(check(withQuestion("가".repeat(51)), CHUNK).reason()).isEqualTo(RejectionReason.TOO_LONG);
        assertThat(check(withQuestion("가".repeat(50)), CHUNK).isAccepted()).isTrue();
        assertThat(check(withOptions(mc(), List.of("가".repeat(31), "창문 옆", "문 앞"), List.of("창문 옆")), CHUNK).reason())
                .isEqualTo(RejectionReason.TOO_LONG);
        assertThat(check(withOptions(mc(), List.of("가".repeat(30), "창문 옆", "문 앞"), List.of("창문 옆")), CHUNK).isAccepted())
                .isTrue();
        assertThat(check(withExplanation("가".repeat(51)), CHUNK).reason()).isEqualTo(RejectionReason.TOO_LONG);
        assertThat(check(withExplanation("가".repeat(50)), CHUNK).isAccepted()).isTrue();
    }

    @Test
    void 조각에_없는_인용문은_거절한다() {
        assertThat(check(withQuotes(mc(), List.of("조각에 전혀 없는 문장입니다 정말로")), CHUNK).reason())
                .isEqualTo(RejectionReason.SOURCE_QUOTE_NOT_FOUND);
    }

    @Test
    void 공백과_줄바꿈이_달라도_인용문을_찾는다() {
        assertThat(check(withQuotes(mc(), List.of("흔들림이 멈추면 전기와 가스를 차단하고, 문을 열어")), CHUNK).isAccepted()).isTrue();
        assertThat(check(withQuotes(mc(), List.of("흔들림이 멈추면\n전기와 가스를\n차단하고, 문을 열어")), CHUNK).isAccepted()).isTrue();
    }

    @Test
    void 인용문이_정규화_후_10자_미만이면_거절한다() {
        assertThat(check(withQuotes(mc(), List.of("탁자 아래로 들어가 몸")), CHUNK).reason())
                .isEqualTo(RejectionReason.SOURCE_QUOTE_TOO_SHORT);
    }

    @Test
    void 메타데이터가_든_인용문은_거절한다() {
        for (String word : List.of("source_url", "http", "retrieved_at", "소관부서", "HTTP")) {
            String text = "앞부분 문장입니다 " + word + " 뒷부분 문장입니다";
            GeneratedQuestion q = withQuotes(mc(), List.of(text));
            assertThat(check(q, new RetrievedChunk(text, "s3://b/a.md", 0.5)).reason())
                    .as(word)
                    .isEqualTo(RejectionReason.SOURCE_QUOTE_METADATA);
        }
    }

    @Test
    void classpath_uri_청크로_통과한_후보의_sourceId는_파일_이름이다() {
        RetrievedChunk local = new RetrievedChunk(TEXT, "classpath:action-guides/fire.md", 0.9);

        assertThat(check(mc(), local).candidate().sourceId()).isEqualTo("fire.md");
    }

    @Test
    void 같은_인용문이_여러_조각에_있으면_점수가_높은_조각을_쓴다() {
        RetrievedChunk low = new RetrievedChunk(TEXT, "s3://bucket/low/old.md", 0.5);
        RetrievedChunk high = new RetrievedChunk(TEXT, "s3://bucket/guides/earthquake.md", 0.9);
        QuestionCandidate c = check(mc(), low, high).candidate();
        assertThat(c.sourceUri()).isEqualTo("s3://bucket/guides/earthquake.md");
        assertThat(c.sourceId()).isEqualTo("earthquake.md");
        assertThat(c.relevanceScore()).isEqualTo(0.9);
        assertThat(c.sourceQuote()).isEqualTo(QUOTE);
        assertThat(c.options()).containsExactly("탁자 아래", "창문 옆", "문 앞");
    }

    @Test
    void 순서_문제의_인용문이_다른_출처에서_나오면_거절한다() {
        RetrievedChunk a = new RetrievedChunk("몸을 보호하고 탁자 다리를 꼭 잡습니다", "s3://b/a.md", 0.8);
        RetrievedChunk b = new RetrievedChunk("전기와 가스를 차단하고 문을 엽니다", "s3://b/b.md", 0.7);
        GeneratedQuestion q = ordering(List.of("몸을 보호하고 탁자 다리를 꼭 잡습니다", "전기와 가스를 차단하고 문을 엽니다"));
        assertThat(check(q, a, b).reason()).isEqualTo(RejectionReason.MIXED_SOURCES);
    }

    @Test
    void 찾은_조각의_출처가_null이면_거절한다() {
        assertThat(check(mc(), new RetrievedChunk(TEXT, null, 0.9)).reason())
                .isEqualTo(RejectionReason.SOURCE_UNKNOWN);
    }

    @Test
    void 순서_문제는_인용문을_줄바꿈으로_잇고_가장_높은_점수를_쓴다() {
        RetrievedChunk a = new RetrievedChunk(TEXT, "s3://bucket/guides/earthquake.md", 0.6);
        RetrievedChunk b = new RetrievedChunk(TEXT + " 덧붙인 문장입니다", "s3://bucket/guides/earthquake.md", 0.8);
        QuestionCandidate c = check(ordering(List.of(QUOTE, QUOTE2, QUOTE3)), a, b).candidate();
        assertThat(c.sourceQuote()).isEqualTo(QUOTE + "\n" + QUOTE2 + "\n" + QUOTE3);
        assertThat(c.relevanceScore()).isEqualTo(0.8);
    }

    @Test
    void 출처_ID가_비었거나_100자를_넘으면_거절한다() {
        assertThat(check(mc(), new RetrievedChunk(TEXT, "s3://b/dir/", 0.9)).reason())
                .isEqualTo(RejectionReason.SOURCE_UNKNOWN);
        assertThat(check(mc(), new RetrievedChunk(TEXT, "s3://b/" + "a".repeat(101), 0.9)).reason())
                .isEqualTo(RejectionReason.SOURCE_UNKNOWN);
        assertThat(check(mc(), new RetrievedChunk(TEXT, "s3://b/" + "a".repeat(100), 0.9)).isAccepted()).isTrue();
    }

    @Test
    void 순서_문제는_모든_인용문을_담은_단일_출처를_고른다() {
        String t1 = "몸을 보호하고 탁자 다리를 꼭 잡습니다";
        String t2 = "전기와 가스를 차단하고 문을 엽니다";
        RetrievedChunk x = new RetrievedChunk(t1, "s3://b/x.md", 0.9);
        RetrievedChunk y1 = new RetrievedChunk(t1, "s3://b/y.md", 0.5);
        RetrievedChunk y2 = new RetrievedChunk(t2, "s3://b/y.md", 0.4);
        QuestionCandidate c = check(ordering(List.of(t1, t2)), x, y1, y2).candidate();
        assertThat(c.sourceUri()).isEqualTo("s3://b/y.md");
        assertThat(c.relevanceScore()).isEqualTo(0.5);
    }

    @Test
    void 조각이_null이거나_비어_있으면_인용문을_못_찾는다() {
        assertThat(validator.check(mc(), null).reason()).isEqualTo(RejectionReason.SOURCE_QUOTE_NOT_FOUND);
        assertThat(validator.check(mc(), List.of()).reason()).isEqualTo(RejectionReason.SOURCE_QUOTE_NOT_FOUND);
    }

    @Test
    void 순서_문제의_인용문_하나가_짧으면_거절한다() {
        assertThat(check(ordering(List.of(QUOTE, "탁자 아래로")), CHUNK).reason())
                .isEqualTo(RejectionReason.SOURCE_QUOTE_TOO_SHORT);
    }

    @Test
    void 순서_정답이_같은_크기여도_중복이_있으면_형식_오류다() {
        GeneratedQuestion base = ordering(List.of(QUOTE));
        assertThat(check(withOptions(base, List.of("가", "나", "다"), List.of("가", "가", "나")), CHUNK).reason())
                .isEqualTo(RejectionReason.INVALID_FORMAT);
    }

    @Test
    void 돌려주는_후보의_리스트는_수정할_수_없다() {
        QuestionCandidate c = check(mc(), CHUNK).candidate();
        assertThatThrownBy(() -> c.options().add("x")).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> c.answer().add("x")).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void checkContent는_근거_없이_문구만_검사한다() {
        GeneratedQuestion q = mc();
        assertThat(validator.checkContent(q.type(), q.question(), q.options(), q.answer(), q.explanation())).isEmpty();
        assertThat(validator.checkContent(q.type(), "흔들릴 때\u2022어디", q.options(), q.answer(), q.explanation()))
                .contains(RejectionReason.FORBIDDEN_CHARACTER);
    }

    @Test
    void normalizeForMatch는_NFC_후_공백을_없앤다() {
        assertThat(QuestionCandidateValidator.normalizeForMatch("가\u1100 나\n다")).isEqualTo("가\u1100나다");
        assertThat(QuestionCandidateValidator.normalizeForMatch("\u1112\u1161\u11AB a b")).isEqualTo("한ab");
    }

    @Test
    void 순서_문제는_보기가_섞여_있어도_후보_보기를_정답_순서로_바꾼다() {
        GeneratedQuestion shuffled = new GeneratedQuestion(
                QuestionType.ORDERING,
                "순서대로 놓아 보세요",
                List.of("가스 차단", "몸 보호", "다리 잡기"),
                List.of("몸 보호", "다리 잡기", "가스 차단"),
                "차례대로 해요",
                List.of(QUOTE));

        QuestionCheckResult result = check(shuffled, CHUNK);

        assertThat(result.isAccepted()).isTrue();
        assertThat(result.candidate().options()).containsExactly("몸 보호", "다리 잡기", "가스 차단");
    }

    @Test
    void 점수가_같으면_사전순으로_앞선_출처를_고른다() {
        GeneratedQuestion q = withQuestion("탁자 아래로 들어갈까요");

        QuestionCheckResult result = check(q,
                new RetrievedChunk(TEXT, "s3://kb/b.md", 0.7),
                new RetrievedChunk(TEXT, "s3://kb/a.md", 0.7));

        assertThat(result.isAccepted()).isTrue();
        assertThat(result.candidate().sourceUri()).isEqualTo("s3://kb/a.md");
    }
}
