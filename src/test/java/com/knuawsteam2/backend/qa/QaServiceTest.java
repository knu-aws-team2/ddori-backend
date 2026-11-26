package com.knuawsteam2.backend.qa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.global.aws.AwsBedrockProperties;
import com.knuawsteam2.backend.global.aws.BedrockGuardrailClient;
import com.knuawsteam2.backend.global.aws.GuardrailCheckException;
import com.knuawsteam2.backend.global.aws.GuardrailRef;
import com.knuawsteam2.backend.global.aws.GuardrailResult;
import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;
import com.knuawsteam2.backend.global.retrieval.ActionGuideCatalog;
import com.knuawsteam2.backend.global.retrieval.ActionGuideSection;
import com.knuawsteam2.backend.global.retrieval.FakeKnowledgeBaseRetriever;
import com.knuawsteam2.backend.global.retrieval.KnowledgeBaseRetrievalException;
import com.knuawsteam2.backend.global.retrieval.KnowledgeBaseRetriever;
import com.knuawsteam2.backend.global.retrieval.RetrievedChunk;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class QaServiceTest {

    static final String QUESTION = "비밀질문지진이나면어떻게해";
    static final String ANSWER = "지진이 나면 탁자 아래로 들어가요.";
    static final String QUOTE = "지진으로 흔들리는 동안은 탁자 아래로 들어가 몸을 보호합니다";
    static final RetrievedChunk CHUNK =
            new RetrievedChunk(QUOTE + ". 흔들림이 멈추면 나옵니다.", "fake://earthquake.md", 0.8,
                    "지진 국민행동요령", "https://eq");

    ChildRepository childRepository = mock(ChildRepository.class);
    KnowledgeBaseRetriever retriever = mock(KnowledgeBaseRetriever.class);
    QaAnswerGenerator generator = mock(QaAnswerGenerator.class);
    @SuppressWarnings("unchecked")
    ObjectProvider<QaAnswerGenerator> generatorProvider = mock(ObjectProvider.class);
    BedrockGuardrailClient guardrail = mock(BedrockGuardrailClient.class);
    @SuppressWarnings("unchecked")
    ObjectProvider<BedrockGuardrailClient> guardrailProvider = mock(ObjectProvider.class);
    @SuppressWarnings("unchecked")
    ObjectProvider<AwsBedrockProperties> bedrockPropertiesProvider = mock(ObjectProvider.class);
    static final GuardrailRef QA_REF = new GuardrailRef("qa-id", "1");
    QaService service;

    @BeforeEach
    void setUp() {
        when(childRepository.findById(1L)).thenReturn(Optional.of(mock(Child.class)));
        when(generatorProvider.getIfAvailable()).thenReturn(generator);
        when(generator.name()).thenReturn("stub");
        QaAiProperties properties = new QaAiProperties(null, null, null, null, null, null, null, null, null);
        ActionGuideCatalog catalog = new ActionGuideCatalog(
                List.of(new ActionGuideSection("earthquake.md", "지진 국민행동요령", "https://eq", "h", "t")));
        when(guardrailProvider.getIfAvailable()).thenReturn(guardrail);
        when(guardrail.checkGrounded(any(), any(), any(), any())).thenReturn(new GuardrailResult(false, List.of()));
        useQaGuardrail(QA_REF);
        service = new QaService(childRepository, retriever, generatorProvider,
                new QaEvidenceSelector(properties, catalog), properties, guardrailProvider,
                bedrockPropertiesProvider);
    }

    private void useQaGuardrail(GuardrailRef ref) {
        when(bedrockPropertiesProvider.getIfAvailable()).thenReturn(new AwsBedrockProperties(
                true, null, new AwsBedrockProperties.Guardrails(null, ref), null, null));
    }

    @Test
    void 조각이_없으면_생성기를_부르지_않고_고정_문장을_돌려준다() {
        when(retriever.retrieve(QUESTION)).thenReturn(List.of());

        QaResponse response = service.ask(1L, QUESTION);

        assertThat(response).isEqualTo(QaResponse.notGrounded());
        verifyNoInteractions(generator);
    }

    @Test
    void 모든_조각이_최소_점수_미만이면_생성기를_부르지_않고_고정_문장을_돌려준다() {
        when(retriever.retrieve(QUESTION)).thenReturn(List.of(
                new RetrievedChunk("가", "fake://earthquake.md", 0.49), new RetrievedChunk("나", "fake://a.md", 0.1)));

        assertThat(service.ask(1L, QUESTION)).isEqualTo(QaResponse.notGrounded());
        verifyNoInteractions(generator);
    }

    @Test
    void 모델이_근거_없다고_하면_고정_문장을_돌려준다() {
        when(retriever.retrieve(QUESTION)).thenReturn(List.of(CHUNK));
        when(generator.generate(any(), any())).thenReturn(new QaDraft(false, "", List.of()));

        assertThat(service.ask(1L, QUESTION)).isEqualTo(QaResponse.notGrounded());
    }

    @Test
    void 검색이_실패하면_답변_실패_예외로_바꾼다() {
        when(retriever.retrieve(QUESTION)).thenThrow(new KnowledgeBaseRetrievalException("검색 실패", null));

        assertThatThrownBy(() -> service.ask(1L, QUESTION)).isInstanceOf(QaAnswerFailedException.class);
        verifyNoInteractions(generator);
    }

    @Test
    void 생성기가_RuntimeException을_던지면_답변_실패_예외로_감싼다() {
        when(retriever.retrieve(QUESTION)).thenReturn(List.of(CHUNK));
        when(generator.generate(any(), any())).thenThrow(new IllegalStateException("깨짐"));

        assertThatThrownBy(() -> service.ask(1L, QUESTION)).isInstanceOf(QaAnswerFailedException.class);
    }

    @Test
    void 생성기가_던진_답변_실패_예외는_그대로_올린다() {
        when(retriever.retrieve(QUESTION)).thenReturn(List.of(CHUNK));
        QaAnswerFailedException failure = new QaAnswerFailedException();
        when(generator.generate(any(), any())).thenThrow(failure);

        assertThatThrownBy(() -> service.ask(1L, QUESTION)).isSameAs(failure);
    }

    @Test
    void 생성기가_없으면_검색_전에_서비스_불가_예외를_던진다() {
        when(generatorProvider.getIfAvailable()).thenReturn(null);

        assertThatThrownBy(() -> service.ask(1L, QUESTION)).isInstanceOf(QaUnavailableException.class);
        verifyNoInteractions(retriever);
    }

    @Test
    void 지워진_아이는_UNAUTHORIZED다() {
        when(childRepository.findById(2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.ask(2L, QUESTION))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED));
        verifyNoInteractions(retriever, generator);
    }

    @Test
    void 정상_흐름은_근거와_출처를_돌려주고_로그에는_질문과_답과_인용을_남기지_않는다(CapturedOutput output) {
        when(retriever.retrieve(QUESTION)).thenReturn(List.of(CHUNK));
        when(generator.generate(any(), any())).thenReturn(new QaDraft(true, ANSWER, List.of(QUOTE)));

        QaResponse response = service.ask(1L, QUESTION);

        assertThat(response.grounded()).isTrue();
        assertThat(response.sources().get(0).fileName()).isEqualTo("earthquake.md");
        assertThat(response.sources().get(0).quotes()).containsExactly(QUOTE);
        assertThat(output.getAll()).contains("grounded=true").contains("earthquake.md").contains("droppedByCap=0")
                .contains("guardrail=true");
        assertThat(output.getAll()).doesNotContain(QUESTION).doesNotContain(ANSWER).doesNotContain(QUOTE);
    }

    @Test
    void Guardrail을_통과하면_근거_있는_응답을_그대로_돌려주고_통과한_조각만_근거로_넘긴다() {
        RetrievedChunk low = new RetrievedChunk("점수 미달 조각", "fake://a.md", 0.1);
        when(retriever.retrieve(QUESTION)).thenReturn(List.of(CHUNK, low));
        when(generator.generate(any(), any())).thenReturn(new QaDraft(true, ANSWER, List.of(QUOTE)));
        when(guardrail.checkGrounded(any(), any(), any(), any())).thenReturn(new GuardrailResult(false, List.of()));

        QaResponse response = service.ask(1L, QUESTION);

        assertThat(response.grounded()).isTrue();
        assertThat(response.answer()).isEqualTo(ANSWER);
        verify(guardrail).checkGrounded(QA_REF, CHUNK.text(), QUESTION, ANSWER);
    }

    @Test
    void 출처에_남은_조각이_여럿이면_빈_줄로_이어_근거로_넘긴다() {
        String secondQuote = "흔들림이 멈추면 계단을 이용해 밖으로 나옵니다";
        RetrievedChunk second = new RetrievedChunk(secondQuote + ".", "fake://earthquake.md", 0.7,
                "지진 국민행동요령", "https://eq");
        when(retriever.retrieve(QUESTION)).thenReturn(List.of(CHUNK, second));
        when(generator.generate(any(), any())).thenReturn(new QaDraft(true, ANSWER, List.of(QUOTE, secondQuote)));
        when(guardrail.checkGrounded(any(), any(), any(), any())).thenReturn(new GuardrailResult(false, List.of()));

        service.ask(1L, QUESTION);

        verify(guardrail).checkGrounded(QA_REF, CHUNK.text() + "\n\n" + second.text(), QUESTION, ANSWER);
    }

    @Test
    void 답을_지지하는_조각이_출처에서_빠지면_Guardrail_근거에서도_빠진다() {
        RetrievedChunk unquoted = new RetrievedChunk("지진이 나면 엘리베이터 대신 계단을 이용합니다.",
                "fake://earthquake.md", 0.7, "지진 국민행동요령", "https://eq");
        when(retriever.retrieve(QUESTION)).thenReturn(List.of(CHUNK, unquoted));
        when(generator.generate(any(), any())).thenReturn(
                new QaDraft(true, "지진이 나면 계단으로 내려가요.", List.of(QUOTE)));
        when(guardrail.checkGrounded(QA_REF, CHUNK.text(), QUESTION, "지진이 나면 계단으로 내려가요."))
                .thenReturn(new GuardrailResult(true, List.of("GROUNDING")));

        QaResponse response = service.ask(1L, QUESTION);

        assertThat(response).isEqualTo(QaResponse.notGrounded());
        verify(guardrail).checkGrounded(QA_REF, CHUNK.text(), QUESTION, "지진이 나면 계단으로 내려가요.");
    }

    @Test
    void 인용_상한으로_출처에서_잘린_조각은_Guardrail_근거에_넣지_않는다() {
        String q1 = "첫째 문장은 이렇게 적혀 있어요";
        String q2 = "둘째 문장은 이렇게 적혀 있어요";
        String q3 = "셋째 문장은 이렇게 적혀 있어요";
        String q4 = "넷째 문장은 이렇게 적혀 있어요";
        RetrievedChunk first = new RetrievedChunk(q1 + ". " + q2 + ".", "fake://earthquake.md", 0.9,
                "지진 국민행동요령", "https://eq");
        RetrievedChunk second = new RetrievedChunk(q3 + ".", "fake://fire.md", 0.8,
                "화재 국민행동요령", "https://fire");
        RetrievedChunk dropped = new RetrievedChunk(q4 + ".", "fake://water.md", 0.7,
                "호우 국민행동요령", "https://water");
        when(retriever.retrieve(QUESTION)).thenReturn(List.of(first, second, dropped));
        when(generator.generate(any(), any())).thenReturn(new QaDraft(true, ANSWER, List.of(q1, q2, q3, q4)));
        when(guardrail.checkGrounded(any(), any(), any(), any())).thenReturn(new GuardrailResult(false, List.of()));

        QaResponse response = service.ask(1L, QUESTION);

        assertThat(response.grounded()).isTrue();
        assertThat(response.sources()).extracting(QaSource::fileName).containsExactly("earthquake.md", "fire.md");
        verify(guardrail).checkGrounded(QA_REF, first.text() + "\n\n" + second.text(), QUESTION, ANSWER);
    }

    @Test
    void Guardrail이_막으면_고정_문장을_돌려주고_로그에는_정책_이름만_남긴다(CapturedOutput output) {
        when(retriever.retrieve(QUESTION)).thenReturn(List.of(CHUNK));
        when(generator.generate(any(), any())).thenReturn(new QaDraft(true, ANSWER, List.of(QUOTE)));
        when(guardrail.checkGrounded(any(), any(), any(), any()))
                .thenReturn(new GuardrailResult(true, List.of("GROUNDING")));

        QaResponse response = service.ask(1L, QUESTION);

        assertThat(response).isEqualTo(QaResponse.notGrounded());
        assertThat(output.getAll()).contains("reason=GUARDRAIL_BLOCKED").contains("GROUNDING");
        assertThat(output.getAll()).doesNotContain(QUESTION).doesNotContain(ANSWER).doesNotContain(QUOTE);
    }

    @Test
    void 생성기가_안전_차단을_알리면_고정_문장을_돌려주고_Guardrail은_부르지_않는다(CapturedOutput output) {
        when(retriever.retrieve(QUESTION)).thenReturn(List.of(CHUNK));
        when(generator.generate(any(), any())).thenThrow(new QaAnswerBlockedException());

        QaResponse response = service.ask(1L, QUESTION);

        assertThat(response).isEqualTo(QaResponse.notGrounded());
        assertThat(output.getAll()).contains("reason=SAFETY_BLOCKED");
        assertThat(output.getAll()).doesNotContain(QUESTION).doesNotContain(ANSWER).doesNotContain(QUOTE);
        verify(guardrail, never()).checkGrounded(any(), any(), any(), any());
    }

    @Test
    void Guardrail_검사가_실패하면_답변_실패_예외로_바꾼다() {
        when(retriever.retrieve(QUESTION)).thenReturn(List.of(CHUNK));
        when(generator.generate(any(), any())).thenReturn(new QaDraft(true, ANSWER, List.of(QUOTE)));
        when(guardrail.checkGrounded(any(), any(), any(), any()))
                .thenThrow(new GuardrailCheckException("검사 실패", null));

        assertThatThrownBy(() -> service.ask(1L, QUESTION)).isInstanceOf(QaAnswerFailedException.class);
    }

    @Test
    void 근거_없는_결과에는_Guardrail을_부르지_않는다() {
        when(retriever.retrieve(QUESTION)).thenReturn(List.of());
        service.ask(1L, QUESTION);

        when(retriever.retrieve(QUESTION)).thenReturn(List.of(new RetrievedChunk("가", "fake://a.md", 0.1)));
        service.ask(1L, QUESTION);

        when(retriever.retrieve(QUESTION)).thenReturn(List.of(CHUNK));
        when(generator.generate(any(), any())).thenReturn(new QaDraft(false, "", List.of()));
        service.ask(1L, QUESTION);

        verify(guardrail, never()).checkGrounded(any(), any(), any(), any());
    }

    @Test
    void Bedrock_환경에서_Guardrail_빈이_없으면_검색_전에_서비스_불가_예외를_던진다() {
        when(guardrailProvider.getIfAvailable()).thenReturn(null);

        assertThatThrownBy(() -> service.ask(1L, QUESTION)).isInstanceOf(QaUnavailableException.class);
        verifyNoInteractions(retriever, generator);
    }

    @Test
    void Bedrock_환경에서_Q_A_Guardrail이_설정되지_않았으면_검색_전에_서비스_불가_예외를_던진다() {
        useQaGuardrail(GuardrailRef.none());

        assertThatThrownBy(() -> service.ask(1L, QUESTION)).isInstanceOf(QaUnavailableException.class);
        verifyNoInteractions(retriever, generator, guardrail);
    }

    @Test
    void Bedrock이_꺼진_로컬_환경에서는_Guardrail이_없어도_검사를_건너뛴다() {
        when(bedrockPropertiesProvider.getIfAvailable()).thenReturn(null);
        when(guardrailProvider.getIfAvailable()).thenReturn(null);
        when(retriever.retrieve(QUESTION)).thenReturn(List.of(CHUNK));
        when(generator.generate(any(), any())).thenReturn(new QaDraft(true, ANSWER, List.of(QUOTE)));

        assertThat(service.ask(1L, QUESTION).grounded()).isTrue();
    }

    @Test
    void fake_검색기를_쓰는_로컬_환경에서는_Q_A_Guardrail이_없어도_검사를_건너뛴다() {
        QaAiProperties properties = new QaAiProperties(null, null, null, null, null, null, null, null, null);
        ActionGuideCatalog catalog = new ActionGuideCatalog(
                List.of(new ActionGuideSection("earthquake.md", "지진 국민행동요령", "https://eq", "h", "t")));
        QaService fakeService = new QaService(childRepository, new FakeKnowledgeBaseRetriever(), generatorProvider,
                new QaEvidenceSelector(properties, catalog), properties, guardrailProvider,
                bedrockPropertiesProvider);
        useQaGuardrail(GuardrailRef.none());
        when(generator.generate(any(), any())).thenReturn(new QaDraft(
                true, ANSWER, List.of("지진으로 흔들리는 동안은 탁자 아래로 들어가 몸을 보호하고, 탁자 다리를 꼭 잡습니다")));

        assertThat(fakeService.ask(1L, QUESTION).grounded()).isTrue();
        verify(guardrail, times(0)).checkGrounded(any(), any(), any(), any());
    }
}
