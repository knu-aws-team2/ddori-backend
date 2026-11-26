package com.knuawsteam2.backend.global.aws;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.knuawsteam2.backend.global.retrieval.ActionGuideCatalog;
import com.knuawsteam2.backend.global.retrieval.ActionGuideLoader;
import com.knuawsteam2.backend.global.retrieval.KnowledgeBaseRetrievalException;
import com.knuawsteam2.backend.global.retrieval.RetrievedChunk;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.bedrockagentruntime.BedrockAgentRuntimeClient;
import software.amazon.awssdk.services.bedrockagentruntime.model.KnowledgeBaseRetrievalResult;
import software.amazon.awssdk.services.bedrockagentruntime.model.RetrievalResultContent;
import software.amazon.awssdk.services.bedrockagentruntime.model.RetrievalResultLocation;
import software.amazon.awssdk.services.bedrockagentruntime.model.RetrievalResultS3Location;
import software.amazon.awssdk.services.bedrockagentruntime.model.RetrieveRequest;
import software.amazon.awssdk.services.bedrockagentruntime.model.RetrieveResponse;

class BedrockKnowledgeBaseRetrieverTest {

    private final BedrockAgentRuntimeClient client = mock(BedrockAgentRuntimeClient.class);
    private final BedrockKnowledgeBaseRetriever retriever = new BedrockKnowledgeBaseRetriever(client, "KB123",
            new ActionGuideCatalog(ActionGuideLoader.loadFromClasspath()));

    private static KnowledgeBaseRetrievalResult result(String text, String uri, Double score) {
        KnowledgeBaseRetrievalResult.Builder b = KnowledgeBaseRetrievalResult.builder();
        if (text != null) {
            b.content(RetrievalResultContent.builder().text(text).build());
        }
        if (uri != null) {
            b.location(RetrievalResultLocation.builder()
                    .s3Location(RetrievalResultS3Location.builder().uri(uri).build())
                    .build());
        }
        return b.score(score).build();
    }

    private void respondWith(KnowledgeBaseRetrievalResult... results) {
        given(client.retrieve(any(RetrieveRequest.class)))
                .willReturn(RetrieveResponse.builder().retrievalResults(results).build());
    }

    @Test
    void 요청에_지식_베이스_ID와_질의문을_넣고_검색_설정은_넣지_않는다() {
        respondWith();

        retriever.retrieve("지진 행동요령");

        ArgumentCaptor<RetrieveRequest> captor = ArgumentCaptor.forClass(RetrieveRequest.class);
        verify(client).retrieve(captor.capture());
        assertThat(captor.getValue().knowledgeBaseId()).isEqualTo("KB123");
        assertThat(captor.getValue().retrievalQuery().text()).isEqualTo("지진 행동요령");
        assertThat(captor.getValue().retrievalConfiguration()).isNull();
    }

    @Test
    void 결과의_본문과_S3_위치와_점수를_옮긴다() {
        respondWith(result("가", "s3://b/earthquake.md", 0.8), result("나", "s3://b/fire.md", 0.5));

        List<RetrievedChunk> chunks = retriever.retrieve("q");

        assertThat(chunks).extracting(RetrievedChunk::text, RetrievedChunk::sourceUri, RetrievedChunk::score)
                .containsExactly(
                        tuple("가", "s3://b/earthquake.md", 0.8),
                        tuple("나", "s3://b/fire.md", 0.5));
    }

    @Test
    void 카탈로그에_있는_파일은_출처_제목과_주소를_채우고_모르는_파일과_uri_없음은_null이다() {
        respondWith(result("가", "s3://b/fire.md", 0.8), result("나", "s3://b/unknown.md", 0.5),
                result("다", null, 0.4));

        List<RetrievedChunk> chunks = retriever.retrieve("q");

        assertThat(chunks.get(0).sourceTitle()).isEqualTo("화재 국민행동요령");
        assertThat(chunks.get(0).sourceUrl()).startsWith("https://www.safekorea.go.kr/");
        assertThat(chunks.get(1).sourceTitle()).isNull();
        assertThat(chunks.get(1).sourceUrl()).isNull();
        assertThat(chunks.get(2).sourceTitle()).isNull();
        assertThat(chunks.get(2).sourceUrl()).isNull();
    }

    @Test
    void 본문이_비었거나_없는_결과는_뺀다() {
        respondWith(result(null, "s3://b/a.md", 0.9), result("  ", "s3://b/b.md", 0.9), result("남음", null, 0.1));

        assertThat(retriever.retrieve("q")).extracting(RetrievedChunk::text).containsExactly("남음");
    }

    @Test
    void S3_위치가_없으면_sourceUri는_null이다() {
        respondWith(result("본문", null, 0.3));

        List<RetrievedChunk> chunks = retriever.retrieve("q");

        assertThat(chunks).hasSize(1);
        assertThat(chunks.get(0).sourceUri()).isNull();
        assertThat(chunks.get(0).text()).isEqualTo("본문");
    }

    @Test
    void SDK_예외는_KnowledgeBaseRetrievalException으로_바꾼다() {
        SdkException cause = SdkException.builder().message("x").build();
        willThrow(cause).given(client).retrieve(any(RetrieveRequest.class));

        assertThatThrownBy(() -> retriever.retrieve("q"))
                .isInstanceOf(KnowledgeBaseRetrievalException.class)
                .hasCause(cause);
    }
}
