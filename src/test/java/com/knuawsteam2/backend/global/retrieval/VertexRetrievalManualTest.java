package com.knuawsteam2.backend.global.retrieval;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.global.ai.GoogleCredentialsTokenProvider;
import com.knuawsteam2.backend.global.ai.VertexAiClient;
import com.knuawsteam2.backend.global.ai.VertexAiProperties;
import java.time.Clock;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

/**
 * 실제 Vertex 임베딩으로 검색 품질을 눈으로 확인하는 수동 테스트. 호출 비용이 들어서 환경변수가 모두 있을 때만 돈다.
 * 실행: AI_VERTEX_CREDENTIALS_BASE64, AI_VERTEX_PROJECT_ID를 셸에 두고 이 클래스만 돌린다.
 */
@EnabledIfEnvironmentVariable(named = "AI_VERTEX_CREDENTIALS_BASE64", matches = ".+")
@EnabledIfEnvironmentVariable(named = "AI_VERTEX_PROJECT_ID", matches = ".+")
class VertexRetrievalManualTest {

    private static final List<String> QUESTIONS = List.of(
            "엘리베이터 타도 돼?",
            "지진 나면 밖으로 나가도 돼?",
            "비가 많이 오면 어디로 가?",
            "오늘 급식 뭐야?",
            "공룡은 왜 멸종했어?");

    /** V11 시드 레슨의 topic 원문. 실제 레슨 질의의 상위 점수를 보려고 출력만 하고 단언하지 않는다. */
    private static final List<String> SEED_TOPICS = List.of(
            "지진 발생 시 집 안에서 흔들릴 때 행동요령",
            "지진 흔들림이 멈춘 뒤 계단 대피와 넓은 장소 이동",
            "호우 홍수 태풍 발생 시 실내 대피와 침수 전기 안전",
            "화재 발생 시 알림, 문 손잡이 확인, 계단 대피",
            "폭염 발생 시 물 마시기, 외출 준비, 온열 증상 휴식");

    @Test
    void 실제_임베딩으로_질문별_상위_파일과_점수를_출력한다() {
        String location = System.getenv("AI_VERTEX_LOCATION");
        VertexAiProperties properties = new VertexAiProperties(
                System.getenv("AI_VERTEX_PROJECT_ID"),
                location == null || location.isBlank() ? null : location,
                null,
                System.getenv("AI_VERTEX_CREDENTIALS_BASE64"),
                null, null, null);
        RestClient restClient = RestClient.builder().baseUrl(VertexAiProperties.DEFAULT_BASE_URL).build();
        VertexAiClient client = new VertexAiClient(
                restClient,
                properties,
                new GoogleCredentialsTokenProvider(properties.credentialsBase64()),
                JsonMapper.builder().build());
        String embeddingLocation = System.getenv("AI_RETRIEVAL_EMBEDDING_LOCATION");
        RetrievalProperties.Memory memory = new RetrievalProperties.Memory(
                null,
                embeddingLocation == null || embeddingLocation.isBlank() ? null : embeddingLocation,
                null, 3, 0.0, null);
        InMemoryKnowledgeBaseRetriever retriever = new InMemoryKnowledgeBaseRetriever(
                ActionGuideLoader.loadFromClasspath(),
                new VertexTextEmbedder(client, memory),
                memory,
                Clock.systemUTC());
        retriever.warmUp();

        List<List<RetrievedChunk>> results = QUESTIONS.stream().map(retriever::retrieve).toList();
        for (int i = 0; i < QUESTIONS.size(); i++) {
            String line = results.get(i).stream()
                    .map(c -> fileName(c.sourceUri()) + ":" + String.format("%.3f", c.score()))
                    .collect(Collectors.joining(" "));
            System.out.println(QUESTIONS.get(i) + " | " + line);
        }

        for (String topic : SEED_TOPICS) {
            String line = retriever.retrieve(topic).stream()
                    .map(c -> fileName(c.sourceUri()) + ":" + String.format("%.3f", c.score()))
                    .collect(Collectors.joining(" "));
            System.out.println("[레슨] " + topic + " | " + line);
        }

        // 엘리베이터는 지진과 화재 행동요령 모두에 나온다. 실측(2026-11-26)에서는 earthquake.md 0.649, fire.md 0.635였다.
        assertThat(fileName(results.get(0).get(0).sourceUri())).isIn("earthquake.md", "fire.md");
        assertThat(fileName(results.get(1).get(0).sourceUri())).isEqualTo("earthquake.md");
    }

    private static String fileName(String uri) {
        return uri.substring(uri.lastIndexOf('/') + 1);
    }
}
