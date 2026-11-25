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
        assertThat(properties.connectTimeout()).isEqualTo(Duration.ofSeconds(5));
        assertThat(properties.readTimeout()).isEqualTo(Duration.ofSeconds(25));
        assertThat(properties.mantle()).isNotNull();
        assertThat(properties.mantle().enabled()).isFalse();
        assertThat(properties.mantle().baseUrl()).isNull();
        assertThat(properties.mantle().apiKey()).isNull();
        assertThat(properties.mantle().tokenExpiry()).isEqualTo(Duration.ofMinutes(15));
    }

    @Test
    void 타임아웃이_0_이하면_예외가_난다() {
        assertThatThrownBy(() -> new AwsBedrockProperties(true, Duration.ZERO, Duration.ofSeconds(10), null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AwsBedrockProperties(true, Duration.ofSeconds(-1), Duration.ofSeconds(10), null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AwsBedrockProperties(true, Duration.ofSeconds(5), Duration.ZERO, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AwsBedrockProperties(true, Duration.ofSeconds(5), Duration.ofSeconds(-1), null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 토큰_만료시간이_범위를_벗어나면_예외가_난다() {
        assertThatThrownBy(() -> new AwsBedrockProperties.MantleProperties(true, null, null, Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AwsBedrockProperties.MantleProperties(true, null, null, Duration.ofSeconds(-1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AwsBedrockProperties.MantleProperties(
                        true, null, null, Duration.ofHours(12).plusSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class);

        AwsBedrockProperties.MantleProperties maxAllowed =
                new AwsBedrockProperties.MantleProperties(true, null, null, Duration.ofHours(12));
        assertThat(maxAllowed.tokenExpiry()).isEqualTo(Duration.ofHours(12));
    }

    @Test
    void 문자열로_바꿔도_API_키가_드러나지_않는다() {
        AwsBedrockProperties.MantleProperties withKey = new AwsBedrockProperties.MantleProperties(
                true, "https://bedrock-mantle.ap-southeast-2.api.aws/v1", "secret-bedrock-key", Duration.ofMinutes(15));
        AwsBedrockProperties propertiesWithKey = new AwsBedrockProperties(true, null, null, withKey);

        assertThat(withKey.toString()).doesNotContain("secret-bedrock-key").contains("[PROTECTED]");
        assertThat(propertiesWithKey.toString()).doesNotContain("secret-bedrock-key").contains("[PROTECTED]");

        AwsBedrockProperties.MantleProperties blankKey =
                new AwsBedrockProperties.MantleProperties(false, null, "   ", null);
        AwsBedrockProperties propertiesWithBlankKey = new AwsBedrockProperties(false, null, null, blankKey);

        assertThat(blankKey.toString()).doesNotContain("[PROTECTED]");
        assertThat(propertiesWithBlankKey.toString()).doesNotContain("[PROTECTED]");
    }
}
