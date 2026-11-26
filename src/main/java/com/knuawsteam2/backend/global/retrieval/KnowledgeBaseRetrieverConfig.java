package com.knuawsteam2.backend.global.retrieval;

import com.knuawsteam2.backend.global.ai.VertexAiClient;
import com.knuawsteam2.backend.global.aws.AwsBedrockProperties;
import com.knuawsteam2.backend.global.aws.BedrockKnowledgeBaseRetriever;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.services.bedrockagentruntime.BedrockAgentRuntimeClient;

/**
 * {@code ai.retrieval.provider} 값에 따라 근거 검색기를 고른다. 값이 없으면 {@code aws.bedrock.enabled}가
 * true일 때 {@code bedrock}, 아니면 {@code fake}다. 값을 적으면 항상 그 값이 이긴다.
 * 값은 {@link RetrievalProperties}가 소문자로 맞추고 검증하므로, 대소문자가 달라도 같은 구현을 고른다.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(RetrievalProperties.class)
public class KnowledgeBaseRetrieverConfig {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeBaseRetrieverConfig.class);

    @Bean
    ActionGuideCatalog actionGuideCatalog() {
        return new ActionGuideCatalog(ActionGuideLoader.loadFromClasspath());
    }

    @Bean
    KnowledgeBaseRetriever knowledgeBaseRetriever(
            RetrievalProperties properties,
            @Value("${aws.bedrock.enabled:false}") boolean bedrockEnabled,
            ActionGuideCatalog catalog,
            ObjectProvider<BedrockAgentRuntimeClient> bedrockClient,
            ObjectProvider<AwsBedrockProperties> bedrockProperties,
            ObjectProvider<VertexAiClient> vertexClient) {
        String provider = properties.provider() != null ? properties.provider() : bedrockEnabled ? "bedrock" : "fake";
        return switch (provider) {
            case "bedrock" -> {
                BedrockAgentRuntimeClient client = bedrockClient.getIfAvailable();
                AwsBedrockProperties bedrock = bedrockProperties.getIfAvailable();
                if (client == null || bedrock == null) {
                    throw new IllegalStateException(
                            "ai.retrieval.provider=bedrock이면 AWS_BEDROCK_ENABLED=true와 KNOWLEDGE_BASE_ID가 필요하다.");
                }
                yield new BedrockKnowledgeBaseRetriever(client, bedrock.knowledgeBaseId(), catalog);
            }
            case "memory" -> {
                VertexAiClient client = vertexClient.getIfAvailable();
                if (client == null) {
                    throw new IllegalStateException("ai.retrieval.provider=memory이면 AI_PROVIDER=vertex가 필요하다.");
                }
                yield new InMemoryKnowledgeBaseRetriever(
                        catalog.sections(),
                        new VertexTextEmbedder(client, properties.memory()),
                        properties.memory(),
                        Clock.systemUTC());
            }
            case "fake" -> {
                log.warn("근거 검색기가 fake라 Knowledge Base 대신 고정 근거(fake://)를 쓴다.");
                yield new FakeKnowledgeBaseRetriever();
            }
            default -> throw new IllegalStateException("지원하지 않는 ai.retrieval.provider: " + provider);
        };
    }

    @Bean
    @ConditionalOnProperty(prefix = "ai.retrieval", name = "provider", havingValue = "memory")
    RetrievalWarmUp retrievalWarmUp(KnowledgeBaseRetriever retriever) {
        return new RetrievalWarmUp((InMemoryKnowledgeBaseRetriever) retriever);
    }
}
