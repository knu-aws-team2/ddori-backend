package com.knuawsteam2.backend.global.aws;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class AwsBedrockPropertiesTest {

    @Test
    void 기본값이_적용된다() {
        AwsBedrockProperties properties = new AwsBedrockProperties(false, null, null, null, null);

        assertThat(properties.enabled()).isFalse();
        assertThat(properties.knowledgeBaseId()).isNull();
        assertThat(properties.attemptTimeout()).isEqualTo(Duration.ofSeconds(10));
        assertThat(properties.totalTimeout()).isEqualTo(Duration.ofSeconds(25));
    }

    @Test
    void 쉬운_말_Guardrail_ID와_버전은_앞뒤_공백을_제거한다() {
        AwsBedrockProperties properties =
                new AwsBedrockProperties(true, "kb",
                        new AwsBedrockProperties.Guardrails(new GuardrailRef(" gr-1 ", " 3 "), null), null, null);

        assertThat(properties.guardrails().easyMessage()).isEqualTo(new GuardrailRef("gr-1", "3"));
        assertThat(properties.guardrails().qa().configured()).isFalse();
    }

    @Test
    void guardrails가_없으면_둘_다_설정되지_않은_것으로_본다() {
        AwsBedrockProperties properties = new AwsBedrockProperties(true, "kb", null, null, null);

        assertThat(properties.guardrails().easyMessage().configured()).isFalse();
        assertThat(properties.guardrails().qa().configured()).isFalse();
    }

    @Test
    void 시간_제한이_0_이하면_예외가_난다() {
        assertThatThrownBy(() -> new AwsBedrockProperties(true, "kb", null, Duration.ZERO, Duration.ofSeconds(10)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AwsBedrockProperties(true, "kb", null, Duration.ofSeconds(-1), Duration.ofSeconds(10)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AwsBedrockProperties(true, "kb", null, Duration.ofSeconds(5), Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AwsBedrockProperties(true, "kb", null, Duration.ofSeconds(5), Duration.ofSeconds(-1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 전체_제한이_한_번_제한보다_짧으면_예외가_난다() {
        assertThatThrownBy(() -> new AwsBedrockProperties(true, "kb", null, Duration.ofSeconds(10), Duration.ofSeconds(9)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("total-timeout");

        AwsBedrockProperties equal =
                new AwsBedrockProperties(true, "kb", null, Duration.ofSeconds(10), Duration.ofSeconds(10));
        assertThat(equal.totalTimeout()).isEqualTo(Duration.ofSeconds(10));
    }
}
