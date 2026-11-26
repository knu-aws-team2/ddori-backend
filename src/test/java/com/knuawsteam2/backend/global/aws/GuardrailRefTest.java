package com.knuawsteam2.backend.global.aws;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class GuardrailRefTest {

    @Test
    void ID와_버전은_앞뒤_공백을_제거한다() {
        GuardrailRef ref = new GuardrailRef(" g1 ", " 2 ");

        assertThat(ref.id()).isEqualTo("g1");
        assertThat(ref.version()).isEqualTo("2");
        assertThat(ref.configured()).isTrue();
    }

    @Test
    void 빈_문자열이면_설정되지_않은_것으로_본다() {
        GuardrailRef ref = new GuardrailRef("", "");

        assertThat(ref.id()).isNull();
        assertThat(ref.version()).isNull();
        assertThat(ref.configured()).isFalse();
        assertThat(GuardrailRef.none().configured()).isFalse();
    }

    @Test
    void ID가_있는데_버전이_비어_있으면_예외가_난다() {
        assertThatThrownBy(() -> new GuardrailRef("g1", " "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("버전");
    }
}
