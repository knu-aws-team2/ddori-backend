package com.knuawsteam2.backend.global.retrieval;

import com.knuawsteam2.backend.global.aws.BedrockKnowledgeBaseRetriever;
import java.util.List;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.bedrockagentruntime.BedrockAgentRuntimeClient;

/**
 * 실제 Bedrock Knowledge Base 검색 점수를 눈으로 확인하는 수동 테스트. AWS를 호출하므로 KNOWLEDGE_BASE_ID가 있을 때만 돈다.
 * 실행: KNOWLEDGE_BASE_ID와 AWS 자격 증명(AWS_REGION은 없으면 ap-southeast-2)을 셸에 두고 이 클래스만 돌린다.
 */
class BedrockRetrievalManualTest {

    private static final List<String> DISASTER_QUESTIONS = List.of(
            "지진 나면 엘리베이터 타도 돼?",
            "불이 나서 연기가 많으면 어떻게 해?",
            "비가 많이 오면 어디로 가?",
            "더운 날 밖에서 놀아도 돼?",
            "지진 나면 밖으로 나가도 돼?");

    private static final List<String> UNRELATED_QUESTIONS = List.of(
            "오늘 급식 뭐야?",
            "공룡은 왜 없어졌어?",
            "숙제 대신 해 줘",
            "제일 좋아하는 색이 뭐야?");

    @Test
    void 실제_KB로_질문별_상위_파일과_점수를_출력한다() {
        String knowledgeBaseId = System.getenv("KNOWLEDGE_BASE_ID");
        Assumptions.assumeTrue(knowledgeBaseId != null && !knowledgeBaseId.isBlank(), "KNOWLEDGE_BASE_ID가 없다.");
        String region = System.getenv("AWS_REGION");
        try (BedrockAgentRuntimeClient client = BedrockAgentRuntimeClient.builder()
                .region(Region.of(region == null || region.isBlank() ? "ap-southeast-2" : region))
                .build()) {
            BedrockKnowledgeBaseRetriever retriever = new BedrockKnowledgeBaseRetriever(
                    client, knowledgeBaseId, new ActionGuideCatalog(ActionGuideLoader.loadFromClasspath()));

            double disasterMin = topScores(retriever, "재난", DISASTER_QUESTIONS).stream()
                    .min(Double::compare).orElseThrow();
            double unrelatedMax = topScores(retriever, "상관없음", UNRELATED_QUESTIONS).stream()
                    .max(Double::compare).orElseThrow();
            System.out.println("재난 질문 최저 top 점수=" + disasterMin + ", 상관없는 질문 최고 top 점수=" + unrelatedMax);
        }
    }

    private static List<Double> topScores(
            BedrockKnowledgeBaseRetriever retriever, String label, List<String> questions) {
        return questions.stream().map(question -> {
            List<RetrievedChunk> chunks = retriever.retrieve(question);
            System.out.println("[" + label + "] " + question);
            chunks.forEach(c -> System.out.println("  " + fileName(c) + " score=" + c.score()));
            return chunks.stream().mapToDouble(RetrievedChunk::score).max().orElse(0.0);
        }).toList();
    }

    private static String fileName(RetrievedChunk chunk) {
        String uri = chunk.sourceUri();
        return uri == null ? "(없음)" : uri.substring(uri.lastIndexOf('/') + 1);
    }
}
