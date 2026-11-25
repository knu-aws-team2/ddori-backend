package com.knuawsteam2.backend.global.aws;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Bedrock 이 꺼져 있을 때(기본값)만 고정 근거 검색기를 등록한다. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "aws.bedrock", name = "enabled", havingValue = "false", matchIfMissing = true)
public class FakeKnowledgeBaseRetrieverConfig {

    private static final Logger log = LoggerFactory.getLogger(FakeKnowledgeBaseRetrieverConfig.class);

    @Bean
    KnowledgeBaseRetriever knowledgeBaseRetriever() {
        log.warn("AWS_BEDROCK_ENABLED가 꺼져 있어 Knowledge Base 대신 고정 근거(fake://)를 쓴다.");
        return new FakeKnowledgeBaseRetriever();
    }
}
