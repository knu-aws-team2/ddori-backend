package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class FallbackSentencesTest {

    private static final String SUFFIX = " 가까운 어른과 함께 안내를 확인해요.";

    @Test
    void 지진은_지진_문장에_공통_문구가_붙는다() {
        assertThat(FallbackSentences.of("지진"))
                .isEqualTo("땅이 흔들리는 지진 알림이 왔어요." + SUFFIX);
    }

    @Test
    void 미세먼지와_황사는_같은_문장이다() {
        assertThat(FallbackSentences.of("미세먼지"))
                .isEqualTo("공기가 많이 나쁘다는 알림이 왔어요." + SUFFIX)
                .isEqualTo(FallbackSentences.of("황사"));
    }

    @Test
    void null과_빈_값과_모르는_종류는_일반_문장이다() {
        String expected = "재난 알림이 왔어요." + SUFFIX;
        assertThat(FallbackSentences.of(null)).isEqualTo(expected);
        assertThat(FallbackSentences.of("")).isEqualTo(expected);
        assertThat(FallbackSentences.of("  ")).isEqualTo(expected);
        assertThat(FallbackSentences.of("우주괴물")).isEqualTo(expected);
    }

    @Test
    void 앞뒤_공백은_잘라서_찾는다() {
        assertThat(FallbackSentences.of(" 지진 ")).isEqualTo(FallbackSentences.of("지진"));
    }
}
