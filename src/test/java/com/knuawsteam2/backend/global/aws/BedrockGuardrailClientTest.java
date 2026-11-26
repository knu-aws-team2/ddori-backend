package com.knuawsteam2.backend.global.aws;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.ApplyGuardrailRequest;
import software.amazon.awssdk.services.bedrockruntime.model.ApplyGuardrailResponse;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailContentPolicyAction;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailContentFilterType;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailContextualGroundingFilterType;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailContextualGroundingPolicyAction;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailAction;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailAssessment;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailContentFilter;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailContentPolicyAssessment;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailContentQualifier;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailContentSource;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailContextualGroundingFilter;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailContextualGroundingPolicyAssessment;

@ExtendWith(MockitoExtension.class)
class BedrockGuardrailClientTest {

    static final String SOURCE_TEXT = "원문 재난문자 내용입니다.";
    static final String QUERY_TEXT = "쉬운 말로 바꿔 줘.";
    static final String ANSWER_TEXT = "아이에게 나갈 쉬운 문장이에요.";

    static final GuardrailRef REF = new GuardrailRef("gr-123", "2");

    @Mock
    BedrockRuntimeClient runtime;

    BedrockGuardrailClient client;

    @BeforeEach
    void setUp() {
        client = new BedrockGuardrailClient(runtime);
    }

    @Test
    void 요청에_출력_소스와_세_가지_qualifier_Guardrail_ID_버전을_담는다() {
        given(runtime.applyGuardrail(any(ApplyGuardrailRequest.class)))
                .willReturn(ApplyGuardrailResponse.builder().action(GuardrailAction.NONE).build());

        client.checkGrounded(REF, SOURCE_TEXT, QUERY_TEXT, ANSWER_TEXT);

        ArgumentCaptor<ApplyGuardrailRequest> captor = ArgumentCaptor.forClass(ApplyGuardrailRequest.class);
        Mockito.verify(runtime).applyGuardrail(captor.capture());
        ApplyGuardrailRequest request = captor.getValue();
        assertThat(request.guardrailIdentifier()).isEqualTo("gr-123");
        assertThat(request.guardrailVersion()).isEqualTo("2");
        assertThat(request.source()).isEqualTo(GuardrailContentSource.OUTPUT);
        assertThat(request.content()).hasSize(3);
        assertThat(request.content().get(0).text().text()).isEqualTo(SOURCE_TEXT);
        assertThat(request.content().get(0).text().qualifiers())
                .containsExactly(GuardrailContentQualifier.GROUNDING_SOURCE);
        assertThat(request.content().get(1).text().text()).isEqualTo(QUERY_TEXT);
        assertThat(request.content().get(1).text().qualifiers()).containsExactly(GuardrailContentQualifier.QUERY);
        assertThat(request.content().get(2).text().text()).isEqualTo(ANSWER_TEXT);
        assertThat(request.content().get(2).text().qualifiers())
                .containsExactly(GuardrailContentQualifier.GUARD_CONTENT);
    }

    @Test
    void 한_클라이언트로_부를_때마다_넘긴_Guardrail의_ID와_버전을_쓴다() {
        given(runtime.applyGuardrail(any(ApplyGuardrailRequest.class)))
                .willReturn(ApplyGuardrailResponse.builder().action(GuardrailAction.NONE).build());

        client.checkGrounded(new GuardrailRef("easy", "1"), SOURCE_TEXT, QUERY_TEXT, ANSWER_TEXT);
        client.checkGrounded(new GuardrailRef("qa", "3"), SOURCE_TEXT, QUERY_TEXT, ANSWER_TEXT);

        ArgumentCaptor<ApplyGuardrailRequest> captor = ArgumentCaptor.forClass(ApplyGuardrailRequest.class);
        Mockito.verify(runtime, Mockito.times(2)).applyGuardrail(captor.capture());
        assertThat(captor.getAllValues().get(0).guardrailIdentifier()).isEqualTo("easy");
        assertThat(captor.getAllValues().get(0).guardrailVersion()).isEqualTo("1");
        assertThat(captor.getAllValues().get(1).guardrailIdentifier()).isEqualTo("qa");
        assertThat(captor.getAllValues().get(1).guardrailVersion()).isEqualTo("3");
    }

    @Test
    void 관련성_필터가_막으면_RELEVANCE_이유와_함께_막힌다() {
        GuardrailAssessment assessment = GuardrailAssessment.builder()
                .contextualGroundingPolicy(GuardrailContextualGroundingPolicyAssessment.builder()
                        .filters(GuardrailContextualGroundingFilter.builder()
                                .type(GuardrailContextualGroundingFilterType.RELEVANCE)
                                .threshold(0.7)
                                .score(0.1)
                                .action(GuardrailContextualGroundingPolicyAction.BLOCKED)
                                .build())
                        .build())
                .build();
        given(runtime.applyGuardrail(any(ApplyGuardrailRequest.class)))
                .willReturn(ApplyGuardrailResponse.builder()
                        .action(GuardrailAction.GUARDRAIL_INTERVENED)
                        .assessments(assessment)
                        .build());

        GuardrailResult result = client.checkGrounded(REF, SOURCE_TEXT, QUERY_TEXT, ANSWER_TEXT);

        assertThat(result.blocked()).isTrue();
        assertThat(result.reasons()).containsExactly("RELEVANCE");
    }

    @Test
    void 개입하지_않으면_막히지_않는다() {
        given(runtime.applyGuardrail(any(ApplyGuardrailRequest.class)))
                .willReturn(ApplyGuardrailResponse.builder().action(GuardrailAction.NONE).build());

        GuardrailResult result = client.checkGrounded(REF, SOURCE_TEXT, QUERY_TEXT, ANSWER_TEXT);

        assertThat(result.blocked()).isFalse();
        assertThat(result.reasons()).isEmpty();
    }

    @Test
    void 근거_검사가_막으면_GROUNDING_이유와_함께_막힌다() {
        GuardrailAssessment assessment = GuardrailAssessment.builder()
                .contextualGroundingPolicy(GuardrailContextualGroundingPolicyAssessment.builder()
                        .filters(GuardrailContextualGroundingFilter.builder()
                                .type(GuardrailContextualGroundingFilterType.GROUNDING)
                                .threshold(0.7)
                                .score(0.2)
                                .action(GuardrailContextualGroundingPolicyAction.BLOCKED)
                                .build())
                        .build())
                .build();
        given(runtime.applyGuardrail(any(ApplyGuardrailRequest.class)))
                .willReturn(ApplyGuardrailResponse.builder()
                        .action(GuardrailAction.GUARDRAIL_INTERVENED)
                        .assessments(assessment)
                        .build());

        GuardrailResult result = client.checkGrounded(REF, SOURCE_TEXT, QUERY_TEXT, ANSWER_TEXT);

        assertThat(result.blocked()).isTrue();
        assertThat(result.reasons()).containsExactly("GROUNDING");
    }

    @Test
    void 유해_내용_필터가_막으면_필터_이름이_이유에_들어간다() {
        GuardrailAssessment assessment = GuardrailAssessment.builder()
                .contentPolicy(GuardrailContentPolicyAssessment.builder()
                        .filters(
                                GuardrailContentFilter.builder()
                                        .type(GuardrailContentFilterType.INSULTS)
                                        .action(GuardrailContentPolicyAction.BLOCKED)
                                        .build(),
                                GuardrailContentFilter.builder()
                                        .type(GuardrailContentFilterType.HATE)
                                        .action(GuardrailContentPolicyAction.NONE)
                                        .build())
                        .build())
                .build();
        given(runtime.applyGuardrail(any(ApplyGuardrailRequest.class)))
                .willReturn(ApplyGuardrailResponse.builder()
                        .action(GuardrailAction.GUARDRAIL_INTERVENED)
                        .assessments(assessment)
                        .build());

        GuardrailResult result = client.checkGrounded(REF, SOURCE_TEXT, QUERY_TEXT, ANSWER_TEXT);

        assertThat(result.blocked()).isTrue();
        assertThat(result.reasons()).containsExactly("INSULTS");
    }

    @Test
    void 개입했지만_이유를_알_수_없어도_막는다() {
        given(runtime.applyGuardrail(any(ApplyGuardrailRequest.class)))
                .willReturn(ApplyGuardrailResponse.builder()
                        .action(GuardrailAction.GUARDRAIL_INTERVENED)
                        .build());

        GuardrailResult result = client.checkGrounded(REF, SOURCE_TEXT, QUERY_TEXT, ANSWER_TEXT);

        assertThat(result.blocked()).isTrue();
        assertThat(result.reasons()).isEmpty();
    }

    @Test
    void 알_수_없는_판정이나_판정이_없으면_막는다() {
        given(runtime.applyGuardrail(any(ApplyGuardrailRequest.class)))
                .willReturn(ApplyGuardrailResponse.builder()
                        .action(GuardrailAction.UNKNOWN_TO_SDK_VERSION)
                        .build())
                .willReturn(ApplyGuardrailResponse.builder().build());

        assertThat(client.checkGrounded(REF, SOURCE_TEXT, QUERY_TEXT, ANSWER_TEXT).blocked()).isTrue();
        assertThat(client.checkGrounded(REF, SOURCE_TEXT, QUERY_TEXT, ANSWER_TEXT).blocked()).isTrue();
    }

    @Test
    void SDK_예외는_문장_내용_없이_GuardrailCheckException으로_감싼다() {
        given(runtime.applyGuardrail(any(ApplyGuardrailRequest.class)))
                .willThrow(SdkClientException.create("연결 실패"));

        assertThatThrownBy(() -> client.checkGrounded(REF, SOURCE_TEXT, QUERY_TEXT, ANSWER_TEXT))
                .isInstanceOf(GuardrailCheckException.class)
                .hasMessageNotContaining(SOURCE_TEXT)
                .hasMessageNotContaining(QUERY_TEXT)
                .hasMessageNotContaining(ANSWER_TEXT)
                .hasCauseInstanceOf(SdkClientException.class);
    }

    @Test
    void GuardrailResult는_받은_목록을_복사해_바깥_변경의_영향을_받지_않는다() {
        List<String> reasons = new java.util.ArrayList<>(List.of("GROUNDING"));
        GuardrailResult result = new GuardrailResult(true, reasons);
        reasons.add("INSULTS");

        assertThat(result.reasons()).containsExactly("GROUNDING");
    }
}
