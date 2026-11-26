package com.knuawsteam2.backend.global.retrieval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.knuawsteam2.backend.global.ai.VertexAiClient;
import com.knuawsteam2.backend.global.ai.VertexAiException;
import com.knuawsteam2.backend.global.ai.VertexEmbedRequest;
import com.knuawsteam2.backend.global.ai.VertexEmbedding;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class VertexTextEmbedderTest {

    private final VertexAiClient client = mock(VertexAiClient.class);
    private final RetrievalProperties.Memory memory =
            new RetrievalProperties.Memory("model-x", "us-central1", 256, 3, 0.6, Duration.ofMinutes(1));
    private final VertexTextEmbedder embedder = new VertexTextEmbedder(client, memory);

    private VertexEmbedRequest capture() {
        ArgumentCaptor<VertexEmbedRequest> captor = ArgumentCaptor.forClass(VertexEmbedRequest.class);
        verify(client).embed(captor.capture());
        return captor.getValue();
    }

    @Test
    void 문서는_RETRIEVAL_DOCUMENT와_제목으로_설정값을_담아_요청한다() {
        when(client.embed(any())).thenReturn(new VertexEmbedding(new float[] {1f, 2f}, true));

        TextEmbedding result = embedder.embed("본문", EmbeddingTask.DOCUMENT, "제목");

        VertexEmbedRequest request = capture();
        assertThat(request.taskType()).isEqualTo("RETRIEVAL_DOCUMENT");
        assertThat(request.title()).isEqualTo("제목");
        assertThat(request.text()).isEqualTo("본문");
        assertThat(request.model()).isEqualTo("model-x");
        assertThat(request.outputDimensionality()).isEqualTo(256);
        assertThat(request.location()).isEqualTo("us-central1");
        assertThat(result.values()).containsExactly(1f, 2f);
        assertThat(result.truncated()).isTrue();
    }

    @Test
    void 질문은_RETRIEVAL_QUERY로_제목_없이_요청한다() {
        when(client.embed(any())).thenReturn(new VertexEmbedding(new float[] {1f}, false));

        embedder.embed("질문", EmbeddingTask.QUERY, "무시될 제목");

        VertexEmbedRequest request = capture();
        assertThat(request.taskType()).isEqualTo("RETRIEVAL_QUERY");
        assertThat(request.title()).isNull();
    }

    @Test
    void Vertex_오류는_감싸지_않고_그대로_던진다() {
        VertexAiException failure = new VertexAiException("실패");
        when(client.embed(any())).thenThrow(failure);

        assertThatThrownBy(() -> embedder.embed("질문", EmbeddingTask.QUERY, null)).isSameAs(failure);
    }
}
