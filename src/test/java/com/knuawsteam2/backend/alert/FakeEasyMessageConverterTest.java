package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class FakeEasyMessageConverterTest {

    private static final String ORIGINAL =
            "[행정안전부] 오늘 10:12 대구 북구 북쪽 4km 지역 규모 3.5 지진 발생. 낙하물로부터 몸 보호에 유의 바랍니다.";

    private final FakeEasyMessageConverter converter = new FakeEasyMessageConverter();
    private final DisasterMessage message =
            new DisasterMessage("218001", ORIGINAL, "대구광역시 북구", "긴급재난", "지진", Instant.now());

    @Test
    void 기본_문장과_원문에_들어_있는_단어를_사전_순서로_돌려준다() {
        EasyMessage result = converter.convert(message);

        assertThat(result.sentence()).isEqualTo(FallbackSentences.of("지진"));
        assertThat(result.terms()).extracting(Term::word).containsExactly("낙하물", "규모");
    }

    @Test
    void 결과는_출력_검사를_통과한다() {
        EasyMessage result = converter.convert(message);

        new EasyMessageValidator().validate(ORIGINAL, result);
    }

    @Test
    void 원문에_사전_단어가_없으면_단어_목록이_비어_있다() {
        var plain = new DisasterMessage("1", "오늘 비가 옵니다.", "대구", "안전안내", "호우", Instant.now());

        assertThat(converter.convert(plain).terms()).isEmpty();
    }

    @Test
    void 이름은_fake다() {
        assertThat(converter.name()).isEqualTo("fake");
    }
}
