package com.knuawsteam2.backend.global.retrieval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class RetrievalPropertiesTest {

    @Test
    void memoryProviderFailsWithRemovedMessage() {
        assertThatThrownBy(() -> new RetrievalProperties("memory"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("memory 검색기는 지웠다")
                .hasMessageContaining("bedrock")
                .hasMessageContaining("fake");
    }

    @Test
    void unknownProviderFails() {
        assertThatThrownBy(() -> new RetrievalProperties("vertex"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("ai.retrieval.provider 는 bedrock, fake 중 하나여야 한다.");
    }

    @Test
    void acceptsBedrockAndFake() {
        assertThat(new RetrievalProperties(" Bedrock ").provider()).isEqualTo("bedrock");
        assertThat(new RetrievalProperties("fake").provider()).isEqualTo("fake");
        assertThat(new RetrievalProperties("").provider()).isNull();
    }
}
