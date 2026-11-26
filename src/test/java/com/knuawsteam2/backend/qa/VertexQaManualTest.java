package com.knuawsteam2.backend.qa;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.global.ai.GoogleCredentialsTokenProvider;
import com.knuawsteam2.backend.global.ai.VertexAiClient;
import com.knuawsteam2.backend.global.ai.VertexAiProperties;
import com.knuawsteam2.backend.global.retrieval.ActionGuideCatalog;
import com.knuawsteam2.backend.global.retrieval.ActionGuideLoader;
import com.knuawsteam2.backend.global.retrieval.ActionGuideSection;
import com.knuawsteam2.backend.global.aws.BedrockKnowledgeBaseRetriever;
import com.knuawsteam2.backend.global.retrieval.KnowledgeBaseRetriever;
import com.knuawsteam2.backend.global.retrieval.RetrievedChunk;
import java.util.List;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.web.client.RestClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.bedrockagentruntime.BedrockAgentRuntimeClient;
import tools.jackson.databind.json.JsonMapper;

/**
 * 실제 Bedrock Knowledge Base 검색과 Vertex 생성으로 아이 질문 답변을 눈으로 확인하는 수동 테스트.
 * 호출 비용이 들어서 환경변수가 모두 있을 때만 돈다.
 * 실행: KNOWLEDGE_BASE_ID, AWS 자격 증명(AWS_REGION은 없으면 ap-southeast-2), AI_VERTEX_CREDENTIALS_BASE64,
 * AI_VERTEX_PROJECT_ID를 셸에 두고 이 클래스만 돌린다.
 */
@EnabledIfEnvironmentVariable(named = "AI_VERTEX_CREDENTIALS_BASE64", matches = ".+")
@EnabledIfEnvironmentVariable(named = "AI_VERTEX_PROJECT_ID", matches = ".+")
class VertexQaManualTest {

    private static final List<String> GROUNDED_QUESTIONS = List.of(
            "엘리베이터 타도 돼?",
            "지진 나면 밖으로 나가도 돼?",
            "불이 나면 어떻게 해?",
            "비가 많이 오면 어디로 가?");

    private static final String UNRELATED_QUESTION = "오늘 급식 뭐야?";

    @Test
    void 실제_KB와_Vertex로_질문별_근거_답변을_출력한다() {
        String knowledgeBaseId = System.getenv("KNOWLEDGE_BASE_ID");
        Assumptions.assumeTrue(knowledgeBaseId != null && !knowledgeBaseId.isBlank(), "KNOWLEDGE_BASE_ID가 없다.");
        String awsRegion = System.getenv("AWS_REGION");
        try (BedrockAgentRuntimeClient bedrockClient = BedrockAgentRuntimeClient.builder()
                .region(Region.of(awsRegion == null || awsRegion.isBlank() ? "ap-southeast-2" : awsRegion))
                .build()) {
            run(bedrockClient, knowledgeBaseId);
        }
    }

    private void run(BedrockAgentRuntimeClient bedrockClient, String knowledgeBaseId) {
        String location = System.getenv("AI_VERTEX_LOCATION");
        VertexAiProperties properties = new VertexAiProperties(
                System.getenv("AI_VERTEX_PROJECT_ID"),
                location == null || location.isBlank() ? null : location,
                null,
                System.getenv("AI_VERTEX_CREDENTIALS_BASE64"),
                null, null, null);
        RestClient restClient = RestClient.builder().baseUrl(VertexAiProperties.DEFAULT_BASE_URL).build();
        JsonMapper jsonMapper = JsonMapper.builder().build();
        VertexAiClient client = new VertexAiClient(
                restClient,
                properties,
                new GoogleCredentialsTokenProvider(properties.credentialsBase64()),
                jsonMapper);
        List<ActionGuideSection> sections = ActionGuideLoader.loadFromClasspath();
        KnowledgeBaseRetriever retriever = new BedrockKnowledgeBaseRetriever(
                bedrockClient, knowledgeBaseId, new ActionGuideCatalog(sections));

        QaAiProperties qaProperties = new QaAiProperties(null, null, null, null, null, null, null, null, null);
        VertexQaAnswerGenerator generator = new VertexQaAnswerGenerator(client, qaProperties, jsonMapper);
        QaEvidenceSelector selector = new QaEvidenceSelector(qaProperties, new ActionGuideCatalog(sections));

        int groundedCount = 0;
        for (String question : GROUNDED_QUESTIONS) {
            if (ask(question, retriever, generator, selector, qaProperties).grounded()) {
                groundedCount++;
            }
        }
        QaResponse unrelated = ask(UNRELATED_QUESTION, retriever, generator, selector, qaProperties);

        assertThat(groundedCount).isGreaterThanOrEqualTo(3);
        assertThat(unrelated.grounded()).isFalse();
    }

    private static QaResponse ask(
            String question,
            KnowledgeBaseRetriever retriever,
            VertexQaAnswerGenerator generator,
            QaEvidenceSelector selector,
            QaAiProperties qaProperties) {
        List<RetrievedChunk> retrieved = retriever.retrieve(question);
        double topScore = retrieved == null
                ? 0
                : retrieved.stream().mapToDouble(RetrievedChunk::score).max().orElse(0);
        List<RetrievedChunk> chunks = retrieved == null
                ? List.of()
                : retrieved.stream().filter(c -> c.score() >= qaProperties.minScore()).toList();

        QaResponse response;
        NotGroundedReason reason;
        if (retrieved == null || retrieved.isEmpty()) {
            response = QaResponse.notGrounded();
            reason = NotGroundedReason.NO_CHUNKS;
        } else if (chunks.isEmpty()) {
            response = QaResponse.notGrounded();
            reason = NotGroundedReason.LOW_SCORE;
        } else {
            QaEvidenceSelector.Result result = selector.select(generator.generate(question, chunks), chunks);
            response = result.response();
            reason = result.reason();
        }

        System.out.println("[질문] " + question);
        System.out.println("  topScore=" + topScore + " grounded=" + response.grounded() + " reason=" + reason);
        System.out.println("  answer=" + response.answer());
        for (QaSource source : response.sources()) {
            System.out.println("  출처 " + source.fileName());
            source.quotes().forEach(q -> System.out.println("    인용 " + q));
        }
        return response;
    }
}
