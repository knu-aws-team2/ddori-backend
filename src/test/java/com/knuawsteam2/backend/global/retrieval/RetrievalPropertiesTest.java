package com.knuawsteam2.backend.global.retrieval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class RetrievalPropertiesTest {

    private static RetrievalProperties.Memory memory(
            Integer dimensions, Integer maxResults, Double minScore, Duration retryInterval) {
        return new RetrievalProperties.Memory(null, null, dimensions, maxResults, minScore, retryInterval);
    }

    @Test
    void 값이_없으면_기본값을_채운다() {
        RetrievalProperties p = new RetrievalProperties(null, null);

        assertThat(p.provider()).isEqualTo("fake");
        assertThat(p.memory().embeddingModel()).isEqualTo("gemini-embedding-001");
        assertThat(p.memory().embeddingLocation()).isNull();
        assertThat(p.memory().dimensions()).isEqualTo(768);
        assertThat(p.memory().maxResults()).isEqualTo(3);
        assertThat(p.memory().minScore()).isEqualTo(0.6);
        assertThat(p.memory().retryInterval()).isEqualTo(Duration.ofMinutes(1));
    }

    @Test
    void 빈_문자열은_기본값이나_null로_바꾼다() {
        RetrievalProperties p = new RetrievalProperties(
                " ", new RetrievalProperties.Memory(" ", " ", null, null, null, null));

        assertThat(p.provider()).isEqualTo("fake");
        assertThat(p.memory().embeddingModel()).isEqualTo("gemini-embedding-001");
        assertThat(p.memory().embeddingLocation()).isNull();
    }

    @Test
    void provider는_bedrock_memory_fake만_받는다() {
        assertThatThrownBy(() -> new RetrievalProperties("memroy", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("bedrock, memory, fake");
        assertThat(new RetrievalProperties("MEMORY", null).provider()).isEqualTo("memory");
        assertThat(new RetrievalProperties("bedrock", null).provider()).isEqualTo("bedrock");
    }

    @Test
    void 범위를_벗어난_값은_거절한다() {
        assertThatThrownBy(() -> new RetrievalProperties("fake", memory(0, null, null, null)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RetrievalProperties("fake", memory(null, 0, null, null)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RetrievalProperties("fake", memory(null, null, -0.1, null)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RetrievalProperties("fake", memory(null, null, 1.1, null)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RetrievalProperties("fake", memory(null, null, null, Duration.ZERO)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
