package com.knuawsteam2.backend.global.aws;

import com.knuawsteam2.backend.global.retrieval.KnowledgeBaseRetrievalException;
import com.knuawsteam2.backend.global.retrieval.KnowledgeBaseRetriever;
import com.knuawsteam2.backend.global.retrieval.RetrievedChunk;
import java.util.List;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.bedrockagentruntime.BedrockAgentRuntimeClient;
import software.amazon.awssdk.services.bedrockagentruntime.model.KnowledgeBaseRetrievalResult;
import software.amazon.awssdk.services.bedrockagentruntime.model.RetrieveRequest;

/** Bedrock Knowledge Base 의 Retrieve 로 근거 조각을 찾는다. 질의문과 본문은 로그에 남기지 않는다. */
public class BedrockKnowledgeBaseRetriever implements KnowledgeBaseRetriever {

    private final BedrockAgentRuntimeClient client;
    private final String knowledgeBaseId;

    public BedrockKnowledgeBaseRetriever(BedrockAgentRuntimeClient client, String knowledgeBaseId) {
        this.client = client;
        this.knowledgeBaseId = knowledgeBaseId;
    }

    @Override
    public List<RetrievedChunk> retrieve(String query) {
        // 관리형 KB 는 vectorSearchConfiguration 을 넣으면 ValidationException 이 나므로 넣지 않는다.
        RetrieveRequest request = RetrieveRequest.builder()
                .knowledgeBaseId(knowledgeBaseId)
                .retrievalQuery(q -> q.text(query))
                .build();
        try {
            return client.retrieve(request).retrievalResults().stream()
                    .filter(r -> r.content() != null && r.content().text() != null
                            && !r.content().text().isBlank())
                    .map(BedrockKnowledgeBaseRetriever::toChunk)
                    .toList();
        } catch (SdkException e) {
            throw new KnowledgeBaseRetrievalException("Knowledge Base 검색에 실패했다.", e);
        }
    }

    private static RetrievedChunk toChunk(KnowledgeBaseRetrievalResult r) {
        String uri = null;
        if (r.location() != null && r.location().s3Location() != null) {
            uri = r.location().s3Location().uri();
        }
        return new RetrievedChunk(r.content().text(), uri, r.score() == null ? 0.0 : r.score());
    }
}
