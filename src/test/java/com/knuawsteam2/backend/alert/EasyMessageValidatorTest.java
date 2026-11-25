package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class EasyMessageValidatorTest {

    private static final String ORIGINAL =
            "[행정안전부] 오늘 10:12 대구 북구 북쪽 4km 지역 규모 3.5 지진 발생. 낙하물로부터 몸 보호에 유의 바랍니다.";

    private final EasyMessageValidator validator = new EasyMessageValidator();

    private void assertRejected(EasyMessage output) {
        assertThatThrownBy(() -> validator.validate(ORIGINAL, output))
                .isInstanceOf(EasyMessageConversionException.class);
    }

    private void assertAccepted(EasyMessage output) {
        assertThatCode(() -> validator.validate(ORIGINAL, output)).doesNotThrowAnyException();
    }

    private EasyMessage withSentence(String sentence) {
        return new EasyMessage(sentence, List.of());
    }

    private EasyMessage withTerms(List<Term> terms) {
        return new EasyMessage("땅이 흔들려요.", terms);
    }

    private void assertAccepted(String original, String sentence) {
        assertThatCode(() -> validator.validate(original, withSentence(sentence))).doesNotThrowAnyException();
    }

    private void assertRejected(String original, String sentence) {
        assertThatThrownBy(() -> validator.validate(original, withSentence(sentence)))
                .isInstanceOf(EasyMessageConversionException.class);
    }

    @Test
    void 밖으로_나가지_말라는_문장은_원문에_없어도_통과한다() {
        assertAccepted("야외활동 자제 바랍니다", "비가 많이 와요. 밖으로 나가지 말고 집에 있어요.");
    }

    @Test
    void 밖으로_나가면_안_된다는_문장은_통과한다() {
        assertAccepted("야외활동 자제 바랍니다", "밖으로 나가면 안 돼요.");
    }

    @Test
    void 밖으로_대피하라는_문장은_원문에_없으면_거절한다() {
        assertRejected("야외활동 자제 바랍니다", "밖으로 대피해요.");
    }

    @Test
    void 원문에_야외_대피가_있으면_밖으로_대피하라는_문장은_통과한다() {
        assertAccepted("진동 멈춘 후 야외 대피하며 여진 주의", "흔들림이 멈추면 밖으로 대피해요.");
    }

    @Test
    void 나가지_않으면_처럼_밖으로_나가라는_뜻이면_거절한다() {
        assertRejected("야외활동 자제 바랍니다", "밖으로 나가지 않으면 위험해요.");
        assertRejected("야외활동 자제 바랍니다", "밖으로 나가지 않으면 안 돼요.");
    }

    @Test
    void 원문에_야외만_있고_대피가_없으면_밖으로_나가라는_문장은_거절한다() {
        assertRejected("야외활동 자제 바랍니다", "밖으로 나가요.");
    }

    @Test
    void 밖으로_나가지_말라는_말_뒤에_원문에_없는_행동이_붙으면_거절한다() {
        assertRejected("야외활동 자제 바랍니다", "밖으로 나가지 말고 대피해요.");
    }

    @Test
    void 원문에_대피만_있고_밖으로는_없을_때_밖으로_대피하라는_문장은_거절한다() {
        assertRejected("안전한 곳으로 대피 바랍니다", "밖으로 빨리 대피해요.");
    }

    private static final String GO_OUTSIDE =
            "[기상청] 경주시 규모 3.2 지진 발생 / 낙하물로부터 몸 보호, 진동 멈춘 후 야외 대피하며 여진 주의";
    private static final String STAY_INSIDE = "위험기상 시 야외활동 자제 바랍니다";
    private static final String NO_DIRECTION = "안전에 유의 바랍니다";

    @Test
    void 원문이_밖으로_대피하라는데_나가지_말라고_바꾸면_거절한다() {
        assertRejected(GO_OUTSIDE, "흔들림이 멈춰도 밖으로 나가지 말고 기다려요.");
        assertRejected(GO_OUTSIDE, "흔들림이 멈춰도 밖으로 나가면 안 돼요.");
        assertRejected(GO_OUTSIDE, "흔들림이 멈춰도 밖에 나가지 말고 집 안에 있어요.");
    }

    @Test
    void 원문이_밖으로_대피하라면_밖으로_대피하라는_문장은_통과한다() {
        assertAccepted(GO_OUTSIDE, "흔들림이 멈추면 밖으로 대피해요.");
    }

    @Test
    void 원문이_나가지_말라면_밖에_나가지_말라는_문장은_통과하고_밖으로_나가라는_문장은_거절한다() {
        assertAccepted(STAY_INSIDE, "밖에 나가지 말고 집에 있어요.");
        assertAccepted(STAY_INSIDE, "밖으로 나가면 안 돼요.");
        assertRejected(STAY_INSIDE, "밖으로 대피해요.");
        assertRejected(STAY_INSIDE, "비가 오면 밖으로 빨리 나가요.");
    }

    @Test
    void 원문에_방향이_없으면_밖으로_나가거나_나가지_말라는_문장은_모두_거절한다() {
        assertRejected(NO_DIRECTION, "밖으로 나가지 말고 기다려요.");
        assertRejected(NO_DIRECTION, "밖에 나가지 말고 집에 있어요.");
        assertRejected(NO_DIRECTION, "밖으로 대피해요.");
    }

    @Test
    void 정상_출력은_통과한다() {
        assertAccepted(new EasyMessage("땅이 흔들려요. 떨어지는 물건을 조심해요.",
                List.of(new Term("낙하물", "위에서 떨어지는 물건"))));
    }

    @Test
    void 단어_목록이_비어_있어도_통과한다() {
        assertAccepted(withSentence("땅이 흔들려요."));
    }

    @Test
    void 문장이_비어_있으면_거절한다() {
        assertRejected(withSentence(null));
        assertRejected(withSentence(""));
        assertRejected(withSentence("   "));
    }

    @Test
    void 문장이_코드포인트_100자를_넘으면_거절한다() {
        assertRejected(withSentence("가".repeat(101)));
        assertAccepted(withSentence("가".repeat(100)));
    }

    @Test
    void 한글이_없으면_거절한다() {
        assertRejected(withSentence("Earthquake!"));
    }

    @Test
    void 문장_끝_기호가_4개면_거절한다() {
        assertRejected(withSentence("조심해요. 조심해요. 조심해요. 조심해요."));
    }

    @Test
    void 숫자_사이의_소수점은_문장_끝_기호로_세지_않는다() {
        assertAccepted(withSentence("규모 3.5 지진이 났어요. 몸을 보호해요. 조심해요."));
    }

    @Test
    void 주소_검사는_대소문자를_가리지_않는다() {
        assertRejected(withSentence("HTTP://X.COM 을 봐요."));
        assertRejected(withSentence("WWW.X.COM 을 봐요."));
    }

    @Test
    void 원문에_없는_숫자는_거절한다() {
        assertRejected(withSentence("119에 전화해요."));
    }

    @Test
    void 원문에_있는_숫자는_허용한다() {
        assertAccepted(withSentence("규모 3.5 지진이 났어요."));
    }

    @Test
    void 원문에_없는_주소와_전화번호는_거절한다() {
        assertRejected(withSentence("www.example.com 을 봐요."));
        assertRejected(withSentence("010-1234-5678 로 연락해요."));
    }

    @Test
    void 원문에_없는_행동_키워드는_거절한다() {
        assertRejected(withSentence("책상 아래로 들어가요."));
    }

    @Test
    void 단어_목록이_null이거나_6개면_거절한다() {
        assertRejected(withTerms(null));
        assertRejected(withTerms(List.of(
                new Term("행정안전부", "뜻"), new Term("대구", "뜻"), new Term("북구", "뜻"),
                new Term("북쪽", "뜻"), new Term("지역", "뜻"), new Term("규모", "뜻"))));
    }

    @Test
    void 단어가_원문에_없으면_거절한다() {
        assertRejected(withTerms(List.of(new Term("대피소", "피하는 곳"))));
    }

    @Test
    void 단어가_중복이면_거절한다() {
        assertRejected(withTerms(List.of(new Term("낙하물", "떨어지는 물건"), new Term("낙하물", "물건"))));
    }

    @Test
    void 단어가_21자면_거절한다() {
        String longWord = "가".repeat(21);
        assertThatThrownBy(() -> validator.validate("지진 " + longWord,
                new EasyMessage("땅이 흔들려요.", List.of(new Term(longWord, "뜻")))))
                .isInstanceOf(EasyMessageConversionException.class);
    }

    @Test
    void 뜻이_비어_있거나_41자면_거절한다() {
        assertRejected(withTerms(List.of(new Term("낙하물", ""))));
        assertRejected(withTerms(List.of(new Term("낙하물", "가".repeat(41)))));
    }

    @Test
    void 뜻에_원문에_없는_숫자가_있으면_거절한다() {
        assertRejected(withTerms(List.of(new Term("낙하물", "119로 거는 전화"))));
    }
}
