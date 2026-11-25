package com.knuawsteam2.backend.global.aws;

import java.util.ArrayList;
import java.util.List;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.ApplyGuardrailRequest;
import software.amazon.awssdk.services.bedrockruntime.model.ApplyGuardrailResponse;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailAction;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailAssessment;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailContentBlock;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailContentPolicyAction;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailContentQualifier;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailContentSource;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailContextualGroundingPolicyAction;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailTextBlock;

/**
 * Bedrock {@code ApplyGuardrail}로 생성된 문장을 검사한다. 쉬운 말 변환과 Q&A 답변이 같이 쓴다.
 * 근거 검사(GROUNDING)는 원문(groundingSource)에 없는 내용이 섞였는지 본다.
 */
public class BedrockGuardrailClient {

    private final BedrockRuntimeClient runtime;
    private final String guardrailId;
    private final String guardrailVersion;

    public BedrockGuardrailClient(BedrockRuntimeClient runtime, String guardrailId, String guardrailVersion) {
        this.runtime = runtime;
        this.guardrailId = guardrailId;
        this.guardrailVersion = guardrailVersion;
    }

    public GuardrailResult checkGrounded(String groundingSource, String query, String content) {
        ApplyGuardrailRequest request = ApplyGuardrailRequest.builder()
                .guardrailIdentifier(guardrailId)
                .guardrailVersion(guardrailVersion)
                .source(GuardrailContentSource.OUTPUT)
                .content(
                        block(groundingSource, GuardrailContentQualifier.GROUNDING_SOURCE),
                        block(query, GuardrailContentQualifier.QUERY),
                        block(content, GuardrailContentQualifier.GUARD_CONTENT))
                .build();
        ApplyGuardrailResponse response;
        try {
            response = runtime.applyGuardrail(request);
        } catch (SdkException e) {
            throw new GuardrailCheckException("Guardrail 검사를 하지 못했다. cause=" + e.getClass().getSimpleName(), e);
        }
        if (response.action() != GuardrailAction.GUARDRAIL_INTERVENED) {
            return new GuardrailResult(false, List.of());
        }
        return new GuardrailResult(true, blockedPolicies(response));
    }

    private static GuardrailContentBlock block(String text, GuardrailContentQualifier qualifier) {
        return GuardrailContentBlock.builder()
                .text(GuardrailTextBlock.builder().text(text).qualifiers(qualifier).build())
                .build();
    }

    private static List<String> blockedPolicies(ApplyGuardrailResponse response) {
        List<String> reasons = new ArrayList<>();
        for (GuardrailAssessment assessment : response.assessments()) {
            if (assessment.contextualGroundingPolicy() != null) {
                assessment.contextualGroundingPolicy().filters().stream()
                        .filter(f -> f.action() == GuardrailContextualGroundingPolicyAction.BLOCKED)
                        .forEach(f -> addOnce(reasons, f.typeAsString()));
            }
            if (assessment.contentPolicy() != null) {
                assessment.contentPolicy().filters().stream()
                        .filter(f -> f.action() == GuardrailContentPolicyAction.BLOCKED)
                        .forEach(f -> addOnce(reasons, f.typeAsString()));
            }
        }
        return reasons;
    }

    private static void addOnce(List<String> reasons, String reason) {
        if (!reasons.contains(reason)) {
            reasons.add(reason);
        }
    }
}
