package com.knuawsteam2.backend.global.aws;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;

/**
 * 쉬운 말 변환이나 Q&A의 Guardrail ID는 넣었는데 Bedrock 스위치가 꺼져 있으면 Guardrail 검사가 아무 말 없이 빠진다.
 * 서버가 뜰 때 경고를 남겨 알아챌 수 있게 한다. 스위치가 켜져 있으면 {@link BedrockClientConfig}가 맡는다.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "aws.bedrock", name = "enabled", havingValue = "false", matchIfMissing = true)
class GuardrailDisabledWarning {

    private static final Logger log = LoggerFactory.getLogger(GuardrailDisabledWarning.class);

    GuardrailDisabledWarning(
            @Value("${aws.bedrock.guardrails.easy-message.id:}") String easyMessageId,
            @Value("${aws.bedrock.guardrails.qa.id:}") String qaId) {
        if (hasText(easyMessageId) || hasText(qaId)) {
            log.warn("Guardrail ID는 있지만 AWS_BEDROCK_ENABLED가 꺼져 있어 Guardrail 검사를 하지 않는다. "
                    + "쉬운 말 변환 결과는 앱 검사기만 거치고 Q&A 답은 Guardrail 없이 나간다.");
        }
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
