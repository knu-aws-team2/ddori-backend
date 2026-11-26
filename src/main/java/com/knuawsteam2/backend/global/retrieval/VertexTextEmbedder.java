package com.knuawsteam2.backend.global.retrieval;

import com.knuawsteam2.backend.global.ai.VertexAiClient;
import com.knuawsteam2.backend.global.ai.VertexEmbedRequest;
import com.knuawsteam2.backend.global.ai.VertexEmbedding;

/** {@link VertexAiClient}로 글을 벡터로 바꾼다. Vertex 오류는 감싸지 않고 그대로 올린다. */
public class VertexTextEmbedder implements TextEmbedder {

    private static final String DOCUMENT_TASK = "RETRIEVAL_DOCUMENT";
    private static final String QUERY_TASK = "RETRIEVAL_QUERY";

    private final VertexAiClient client;
    private final RetrievalProperties.Memory memory;

    public VertexTextEmbedder(VertexAiClient client, RetrievalProperties.Memory memory) {
        this.client = client;
        this.memory = memory;
    }

    @Override
    public TextEmbedding embed(String text, EmbeddingTask task, String title) {
        boolean document = task == EmbeddingTask.DOCUMENT;
        VertexEmbedding result = client.embed(new VertexEmbedRequest(
                memory.embeddingModel(),
                text,
                document ? DOCUMENT_TASK : QUERY_TASK,
                document ? title : null,
                memory.dimensions(),
                memory.embeddingLocation()));
        return new TextEmbedding(result.values(), result.truncated());
    }
}
