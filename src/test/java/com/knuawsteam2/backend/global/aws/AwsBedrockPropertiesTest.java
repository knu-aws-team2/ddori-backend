package com.knuawsteam2.backend.global.aws;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class AwsBedrockPropertiesTest {

    @Test
    void 기본값이_적용된다() {
        AwsBedrockProperties properties = new AwsBedrockProperties(false, null, null, null);

        assertThat(properties.enabled()).isFalse();
        assertThat(properties.knowledgeBaseId()).isNull();
        assertThat(properties.connectTimeout()).isEqualTo(Duration.ofSeconds(5));
        assertThat(properties.readTimeout()).isEqualTo(Duration.ofSeconds(25));
    }

    @Test
    void 타임아웃이_0_이하면_예외가_난다() {
        assertThatThrownBy(() -> new AwsBedrockProperties(true, "kb", Duration.ZERO, Duration.ofSeconds(10)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AwsBedrockProperties(true, "kb", Duration.ofSeconds(-1), Duration.ofSeconds(10)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AwsBedrockProperties(true, "kb", Duration.ofSeconds(5), Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AwsBedrockProperties(true, "kb", Duration.ofSeconds(5), Duration.ofSeconds(-1)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
