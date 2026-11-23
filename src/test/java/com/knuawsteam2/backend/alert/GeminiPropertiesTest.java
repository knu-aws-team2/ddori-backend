package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class GeminiPropertiesTest {

    @Test
    void 문자열로_바꿔도_키가_드러나지_않는다() {
        GeminiProperties properties = new GeminiProperties("secret-key", "m", "http://x",
                Duration.ofSeconds(1), Duration.ofSeconds(2), Duration.ofSeconds(3));

        assertThat(properties.toString()).doesNotContain("secret-key").contains("[PROTECTED]");
    }

    @Test
    void 키가_비어_있으면_빈_값으로_보인다() {
        GeminiProperties properties = new GeminiProperties(" ", "m", "http://x", null, null, null);

        assertThat(properties.toString()).doesNotContain("[PROTECTED]");
    }
}
