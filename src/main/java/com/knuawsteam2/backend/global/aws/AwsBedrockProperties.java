package com.knuawsteam2.backend.global.aws;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Bedrock Knowledge Bases 검색 클라이언트 설정. 기본은 꺼져 있어서 로컬과 테스트는 AWS 없이 뜬다.
 * 지식 베이스 ID는 검색(Retrieve)을 부르는 기능(#38, #44)이 공통으로 쓴다.
 *
 * <p>시간 제한은 AWS SDK 옵션 이름 그대로다.
 * {@code attemptTimeout}은 HTTP 요청 한 번, {@code totalTimeout}은 재시도까지 포함한 전체 제한이다.
 * 전체가 한 번보다 길어야 재시도가 들어갈 시간이 남는다.
 */
@ConfigurationProperties("aws.bedrock")
public record AwsBedrockProperties(
        boolean enabled,
        String knowledgeBaseId,
        Guardrails guardrails,
        Duration attemptTimeout,
        Duration totalTimeout) {

    public static final Duration DEFAULT_ATTEMPT_TIMEOUT = Duration.ofSeconds(10);
    public static final Duration DEFAULT_TOTAL_TIMEOUT = Duration.ofSeconds(25);

    public AwsBedrockProperties {
        if (knowledgeBaseId != null) {
            knowledgeBaseId = knowledgeBaseId.trim();
        }
        if (guardrails == null) {
            guardrails = new Guardrails(null, null);
        }
        if (attemptTimeout == null) {
            attemptTimeout = DEFAULT_ATTEMPT_TIMEOUT;
        }
        if (totalTimeout == null) {
            totalTimeout = DEFAULT_TOTAL_TIMEOUT;
        }
        if (attemptTimeout.isZero() || attemptTimeout.isNegative()) {
            throw new IllegalArgumentException("aws.bedrock.attempt-timeout은 0보다 커야 한다.");
        }
        if (totalTimeout.isZero() || totalTimeout.isNegative()) {
            throw new IllegalArgumentException("aws.bedrock.total-timeout은 0보다 커야 한다.");
        }
        if (totalTimeout.compareTo(attemptTimeout) < 0) {
            throw new IllegalArgumentException("aws.bedrock.total-timeout은 attempt-timeout 이상이어야 한다.");
        }
    }

    /** 기능별 Guardrail. 비어 있는 쪽은 그 기능의 검사를 건너뛴다. */
    public record Guardrails(GuardrailRef easyMessage, GuardrailRef qa) {

        public Guardrails {
            if (easyMessage == null) {
                easyMessage = GuardrailRef.none();
            }
            if (qa == null) {
                qa = GuardrailRef.none();
            }
        }

        public boolean anyConfigured() {
            return easyMessage.configured() || qa.configured();
        }
    }
}
