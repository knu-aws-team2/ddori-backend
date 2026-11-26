package com.knuawsteam2.backend.qa;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.global.retrieval.ActionGuideCatalog;
import com.knuawsteam2.backend.global.retrieval.ActionGuideSection;
import com.knuawsteam2.backend.global.retrieval.RetrievedChunk;
import java.util.List;
import org.junit.jupiter.api.Test;

class QaEvidenceSelectorTest {

    private static final String EQ_URI = "fake://earthquake.md";
    private static final String FIRE_URI = "fake://fire.md";
    private static final String ANSWER = "지진이 나면 머리를 보호하고 안전한 곳으로 가요.";

    private final ActionGuideCatalog catalog = new ActionGuideCatalog(List.of(
            new ActionGuideSection("earthquake.md", "지진 국민행동요령", "https://eq", "h", "t"),
            new ActionGuideSection("fire.md", "화재 국민행동요령", "https://fire", "h", "t")));
    private final QaEvidenceSelector selector =
            new QaEvidenceSelector(new QaAiProperties(null, null, null, null, null, null, null, null, null), catalog);

    private static RetrievedChunk eq(String text, double score) {
        return new RetrievedChunk(text, EQ_URI, score, "지진 국민행동요령", "https://eq");
    }

    private static RetrievedChunk fire(String text, double score) {
        return new RetrievedChunk(text, FIRE_URI, score, "화재 국민행동요령", "https://fire");
    }

    private QaEvidenceSelector.Result select(String answer, List<String> quotes, RetrievedChunk... chunks) {
        return selector.select(new QaDraft(true, answer, quotes), List.of(chunks));
    }

    @Test
    void 원문_그대로의_인용은_파일별로_묶여_출처와_함께_나온다() {
        var result = select(ANSWER,
                List.of("튼튼한 탁자 아래로 들어가 몸을 숨깁니다", "엘리베이터는 타지 않고 계단을 이용합니다", "불이 나면 낮은 자세로 대피합니다"),
                eq("튼튼한 탁자 아래로 들어가 몸을 숨깁니다. 엘리베이터는 타지 않고 계단을 이용합니다.", 0.9),
                fire("불이 나면 낮은 자세로 대피합니다.", 0.8));

        assertThat(result.reason()).isNull();
        QaResponse r = result.response();
        assertThat(r.grounded()).isTrue();
        assertThat(r.answer()).isEqualTo(ANSWER);
        assertThat(r.sources()).hasSize(2);
        assertThat(r.sources().get(0).fileName()).isEqualTo("earthquake.md");
        assertThat(r.sources().get(0).title()).isEqualTo("지진 국민행동요령");
        assertThat(r.sources().get(0).sourceUrl()).isEqualTo("https://eq");
        assertThat(r.sources().get(0).quotes()).containsExactly(
                "튼튼한 탁자 아래로 들어가 몸을 숨깁니다", "엘리베이터는 타지 않고 계단을 이용합니다");
        assertThat(r.sources().get(1).fileName()).isEqualTo("fire.md");
        assertThat(r.sources().get(1).quotes()).containsExactly("불이 나면 낮은 자세로 대피합니다");
    }

    @Test
    void 공백과_줄바꿈이_달라도_통과하고_앞_기호는_지운다() {
        var result = select(ANSWER, List.of("- 계단을  이용하여\n이동합니다"),
                eq("엘리베이터를 타지 말고 계단을 이용하여 이동합니다.", 0.9));

        assertThat(result.response().sources()).hasSize(1);
        assertThat(result.response().sources().get(0).quotes()).containsExactly("계단을 이용하여 이동합니다");
    }

    @Test
    void 모델이_띄어쓰기를_지워도_원문의_띄어쓰기로_보여_준다() {
        var result = select(ANSWER, List.of("탁자아래로들어가몸을보호합니다"),
                eq("튼튼한 탁자 아래로 들어가 몸을 보호합니다. 흔들림이 멈추면 나옵니다.", 0.9));

        assertThat(result.response().sources().get(0).quotes()).containsExactly("탁자 아래로 들어가 몸을 보호합니다");
    }

    @Test
    void 원문에서_줄이_바뀐_인용은_한_칸_공백으로_보여_준다() {
        var result = select(ANSWER, List.of("탁자아래로들어가몸을보호합니다"),
                eq("튼튼한 탁자 아래로\n  들어가\n몸을 보호합니다. 흔들림이 멈추면 나옵니다.", 0.9));

        assertThat(result.reason()).isNull();
        assertThat(result.response().sources().get(0).quotes()).containsExactly("탁자 아래로 들어가 몸을 보호합니다");
    }

    @Test
    void 근거에_없는_인용은_버린다() {
        var result = select(ANSWER, List.of("바다에서는 큰 배를 타고 이동합니다"), eq("계단을 이용하여 이동합니다 천천히", 0.9));

        assertThat(result.reason()).isEqualTo(NotGroundedReason.NO_VALID_QUOTE);
        assertThat(result.response()).isEqualTo(QaResponse.notGrounded());
    }

    @Test
    void 메타데이터_단어가_든_인용은_버린다() {
        var chunk = eq("소관부서 행정안전부 입니다 source_url https://eq retrieved_at 2026", 0.9);
        for (String quote : List.of("소관부서 행정안전부 입니다", "source_url https://eq", "retrieved_at 2026 입니다", "SOURCE_URL https://eq")) {
            assertThat(select(ANSWER, List.of(quote), chunk).reason())
                    .as(quote).isEqualTo(NotGroundedReason.NO_VALID_QUOTE);
        }
    }

    @Test
    void 열자_미만과_백이십자_초과_인용은_버린다() {
        String longText = "가".repeat(121);
        var result = select(ANSWER, List.of("계단을 이용해요", longText),
                eq("계단을 이용해요 그리고 " + longText, 0.9));

        assertThat(result.reason()).isEqualTo(NotGroundedReason.NO_VALID_QUOTE);
    }

    @Test
    void 최소_길이는_공백을_뺀_글자로_센다() {
        // 공백 포함 11자지만 공백을 빼면 9자
        var tooShort = select(ANSWER, List.of("가나다 라마바 사아자"), eq("가나다 라마바 사아자 그리고 다른 글", 0.9));
        // 공백을 빼면 정확히 10자
        var enough = select(ANSWER, List.of("가나다 라마바 사아자차"), eq("가나다 라마바 사아자차 그리고 다른 글", 0.9));

        assertThat(tooShort.reason()).isEqualTo(NotGroundedReason.NO_VALID_QUOTE);
        assertThat(enough.reason()).isNull();
        assertThat(enough.response().sources().get(0).quotes()).containsExactly("가나다 라마바 사아자차");
    }

    @Test
    void 최대_길이는_공백을_포함한_보여_주는_글자로_센다() {
        String exactly = "가나 ".repeat(39) + "가나다";
        String over = "가나 ".repeat(40) + "다";
        var ok = select(ANSWER, List.of(exactly), eq(exactly + " 끝", 0.9));
        var tooLong = select(ANSWER, List.of(over), eq(over + " 끝", 0.9));

        assertThat(exactly).hasSize(120);
        assertThat(over).hasSize(121);
        assertThat(ok.reason()).isNull();
        assertThat(tooLong.reason()).isEqualTo(NotGroundedReason.NO_VALID_QUOTE);
    }

    @Test
    void 같은_인용과_포함된_인용은_긴_것_하나만_남는다() {
        var result = select(ANSWER,
                List.of("계단을 이용하여 이동합니다", "엘리베이터를 타지 말고 계단을 이용하여 이동합니다", "계단을 이용하여  이동합니다"),
                eq("엘리베이터를 타지 말고 계단을 이용하여 이동합니다.", 0.9));

        assertThat(result.response().sources()).hasSize(1);
        assertThat(result.response().sources().get(0).quotes())
                .containsExactly("엘리베이터를 타지 말고 계단을 이용하여 이동합니다");
    }

    @Test
    void 파일당_2개_전체_3개를_넘지_않는다() {
        var result = select(ANSWER,
                List.of("첫째 문장은 이렇게 적혀 있어요", "둘째 문장은 이렇게 적혀 있어요", "셋째 문장은 이렇게 적혀 있어요",
                        "넷째 문장은 이렇게 적혀 있어요", "다섯째 문장은 이렇게 적혀 있어요"),
                eq("첫째 문장은 이렇게 적혀 있어요. 둘째 문장은 이렇게 적혀 있어요. 셋째 문장은 이렇게 적혀 있어요.", 0.9),
                fire("넷째 문장은 이렇게 적혀 있어요. 다섯째 문장은 이렇게 적혀 있어요.", 0.8));

        List<QaSource> sources = result.response().sources();
        assertThat(sources).hasSize(2);
        assertThat(sources.get(0).quotes()).containsExactly("첫째 문장은 이렇게 적혀 있어요", "둘째 문장은 이렇게 적혀 있어요");
        assertThat(sources.get(1).quotes()).containsExactly("넷째 문장은 이렇게 적혀 있어요");
        assertThat(result.droppedByCap()).isEqualTo(2);
    }

    @Test
    void 상한에_걸리지_않으면_버린_개수는_0이다() {
        var result = select(ANSWER, List.of("계단을 이용하여 이동합니다"), eq("계단을 이용하여 이동합니다.", 0.9));

        assertThat(result.droppedByCap()).isZero();
    }

    @Test
    void 인용_속_중간점은_그대로_남는다() {
        var result = select(ANSWER, List.of("화염\u00B7연기가 있으면 낮은 자세로 이동합니다"),
                fire("화염\u00B7연기가 있으면 낮은 자세로 이동합니다.", 0.9));

        assertThat(result.response().sources().get(0).quotes())
                .containsExactly("화염\u00B7연기가 있으면 낮은 자세로 이동합니다");
    }

    @Test
    void 조각에_제목이_없으면_카탈로그로_채운다() {
        var result = select(ANSWER, List.of("계단을 이용하여 이동합니다"),
                new RetrievedChunk("계단을 이용하여 이동합니다.", EQ_URI, 0.9));

        QaSource s = result.response().sources().get(0);
        assertThat(s.title()).isEqualTo("지진 국민행동요령");
        assertThat(s.sourceUrl()).isEqualTo("https://eq");
        assertThat(s.fileName()).isEqualTo("earthquake.md");
    }

    @Test
    void 카탈로그에도_없으면_그_인용을_버린다() {
        var result = select(ANSWER, List.of("계단을 이용하여 이동합니다"),
                new RetrievedChunk("계단을 이용하여 이동합니다.", "fake://unknown.md", 0.9));

        assertThat(result.reason()).isEqualTo(NotGroundedReason.NO_VALID_QUOTE);
    }

    @Test
    void 같은_인용이_여러_조각에_있으면_점수_높은_조각의_파일을_쓴다() {
        var result = select(ANSWER, List.of("계단을 이용하여 이동합니다"),
                eq("계단을 이용하여 이동합니다.", 0.6),
                fire("계단을 이용하여 이동합니다.", 0.9));

        assertThat(result.response().sources()).hasSize(1);
        assertThat(result.response().sources().get(0).fileName()).isEqualTo("fire.md");
    }

    @Test
    void 모델이_근거없음이면_MODEL_NOT_GROUNDED() {
        var result = selector.select(new QaDraft(false, ANSWER, List.of("계단을 이용하여 이동합니다")),
                List.of(eq("계단을 이용하여 이동합니다.", 0.9)));

        assertThat(result.reason()).isEqualTo(NotGroundedReason.MODEL_NOT_GROUNDED);
        assertThat(result.response()).isEqualTo(QaResponse.notGrounded());
    }

    @Test
    void 답에_중간점이_있거나_200자를_넘거나_한글이_없으면_INVALID_ANSWER() {
        var chunk = eq("계단을 이용하여 이동합니다.", 0.9);
        List<String> quotes = List.of("계단을 이용하여 이동합니다");
        for (String answer : new String[] {"불\u00B7연기가 나면 피해요.", "가".repeat(201), "hello there", "  ", null,
                "화재\u2014대피해요"}) {
            var result = select(answer, quotes, chunk);
            assertThat(result.reason()).as(String.valueOf(answer)).isEqualTo(NotGroundedReason.INVALID_ANSWER);
            assertThat(result.response()).isEqualTo(QaResponse.notGrounded());
        }
    }

    @Test
    void 남은_인용이_없으면_NO_VALID_QUOTE() {
        var result = select(ANSWER, List.of(), eq("계단을 이용하여 이동합니다.", 0.9));

        assertThat(result.reason()).isEqualTo(NotGroundedReason.NO_VALID_QUOTE);
        assertThat(result.response()).isEqualTo(QaResponse.notGrounded());
    }

    @Test
    void 고정_문장으로_근거없음_응답을_만든다() {
        QaResponse r = QaResponse.notGrounded();

        assertThat(r.grounded()).isFalse();
        assertThat(r.answer()).isEqualTo(QaResponse.NOT_GROUNDED_ANSWER);
        assertThat(r.sources()).isEmpty();
    }

    @Test
    void 최종_출처에_남은_인용이_나온_조각만_중복_없이_돌려준다() {
        RetrievedChunk used = eq("첫째 문장은 이렇게 적혀 있어요. 둘째 문장은 이렇게 적혀 있어요.", 0.9);
        RetrievedChunk unused = eq("인용하지 않은 다른 문단입니다.", 0.85);
        RetrievedChunk droppedByPerSource = eq("파일당 상한에 걸려 빠지는 셋째 문장입니다.", 0.8);
        RetrievedChunk secondUsed = fire("불이 나면 낮은 자세로 대피합니다.", 0.75);

        var result = select(ANSWER,
                List.of("첫째 문장은 이렇게 적혀 있어요", "둘째 문장은 이렇게 적혀 있어요",
                        "파일당 상한에 걸려 빠지는 셋째 문장입니다", "불이 나면 낮은 자세로 대피합니다"),
                used, unused, droppedByPerSource, secondUsed);

        assertThat(result.selectedChunks()).containsExactly(used, secondUsed);
    }
}
