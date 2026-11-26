package com.knuawsteam2.backend.training;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.knuawsteam2.backend.global.ai.VertexAiException;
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
import software.amazon.awssdk.awscore.exception.AwsErrorDetails;
import software.amazon.awssdk.awscore.exception.AwsServiceException;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.bedrockagentruntime.model.BedrockAgentRuntimeException;

@ExtendWith(OutputCaptureExtension.class)
class QuestionGenerationServiceTest {

    static final String TOPIC = "비밀주제지진대피";
    static final String QUOTE = "지진으로 흔들리는 동안은 탁자 아래로 들어가 몸을 보호합니다.";
    static final RetrievedChunk CHUNK = new RetrievedChunk(QUOTE + " 흔들림이 멈추면 나옵니다.", "s3://kb/earthquake.md", 0.8);

    TrainingLessonRepository lessonRepository = mock(TrainingLessonRepository.class);
    KnowledgeBaseRetriever retriever = mock(KnowledgeBaseRetriever.class);
    QuestionGenerator generator = mock(QuestionGenerator.class);
    @SuppressWarnings("unchecked")
    ObjectProvider<QuestionGenerator> generatorProvider = mock(ObjectProvider.class);
    QuestionGenerationService service;

    @BeforeEach
    void setUp() {
        TrainingLesson lesson = mock(TrainingLesson.class);
        when(lesson.getTopic()).thenReturn(TOPIC);
        when(lessonRepository.findWithSectionById(1L)).thenReturn(Optional.of(lesson));
        when(retriever.retrieve(TOPIC)).thenReturn(List.of(CHUNK));
        when(generatorProvider.getIfAvailable()).thenReturn(generator);
        when(generator.name()).thenReturn("stub");
        service = new QuestionGenerationService(
                lessonRepository, retriever, generatorProvider, new QuestionCandidateValidator(),
                new QuizAiProperties(null, null, null, null, null, null));
    }

    static GeneratedQuestion ox(String question, String quote) {
        return new GeneratedQuestion(QuestionType.OX, question, List.of("O", "X"), List.of("O"), "몸을 지켜요.", List.of(quote));
    }

    static GeneratedQuestion goodOx(String question) {
        return ox(question, QUOTE);
    }

    static QuestionCandidateRequest req(int ox, int mc, int ordering) {
        return new QuestionCandidateRequest(ox, mc, ordering);
    }

    @Test
    void 수_범위를_벗어나면_INVALID_INPUT이다() {
        for (QuestionCandidateRequest r : List.of(req(0, 0, 0), req(5, 0, 0), req(3, 3, 1), req(-1, 2, 0))) {
            assertThatThrownBy(() -> service.generate(1L, r)).isInstanceOf(InvalidQuestionCountException.class);
        }
        verifyNoInteractions(retriever);
    }

    @Test
    void 유형별_상한은_설정값을_따른다() {
        QuestionGenerationService wider = new QuestionGenerationService(
                lessonRepository, retriever, generatorProvider, new QuestionCandidateValidator(),
                new QuizAiProperties(null, null, null, null, 5, 6));
        when(generator.generate(any(), any(), any())).thenReturn(List.of(goodOx("탁자 아래로 들어갈까요")));

        assertThat(wider.generate(1L, req(5, 0, 0)).requestedCount()).isEqualTo(5);
        assertThatThrownBy(() -> wider.generate(1L, req(6, 0, 0))).isInstanceOf(InvalidQuestionCountException.class);
    }

    @Test
    void 레슨이_없으면_LessonNotFoundException() {
        assertThatThrownBy(() -> service.generate(99L, req(1, 0, 0))).isInstanceOf(LessonNotFoundException.class);
    }

    @Test
    void 검색_결과가_없으면_GroundingNotFoundException이고_생성기를_부르지_않는다() {
        when(retriever.retrieve(TOPIC)).thenReturn(List.of());
        assertThatThrownBy(() -> service.generate(1L, req(1, 0, 0))).isInstanceOf(GroundingNotFoundException.class);
        verify(generator, never()).generate(any(), any(), any());
    }

    @Test
    void 검색이나_생성이_실패하면_QuestionGenerationFailedException이다() {
        when(retriever.retrieve(TOPIC)).thenThrow(new KnowledgeBaseRetrievalException("실패", null));
        assertThatThrownBy(() -> service.generate(1L, req(1, 0, 0))).isInstanceOf(QuestionGenerationFailedException.class);

        doReturn(List.of(CHUNK)).when(retriever).retrieve(TOPIC);
        when(generator.generate(any(), any(), any())).thenThrow(new QuestionGenerationFailedException());
        assertThatThrownBy(() -> service.generate(1L, req(1, 0, 0))).isInstanceOf(QuestionGenerationFailedException.class);
    }

    @Test
    void 생성기가_없으면_QuestionGenerationUnavailableException이다() {
        when(generatorProvider.getIfAvailable()).thenReturn(null);
        assertThatThrownBy(() -> service.generate(1L, req(1, 0, 0)))
                .isInstanceOf(QuestionGenerationUnavailableException.class);
    }

    @Test
    void 요청보다_많은_유형은_통과한_것_중_앞에서부터_자른다() {
        when(generator.generate(any(), any(), any())).thenReturn(List.of(
                ox("없는 근거로 만든 문제 첫째", "없는 인용문입니다 없는 인용문입니다"),
                goodOx("탁자 아래로 들어갈까요 둘째"),
                goodOx("탁자 아래로 들어갈까요 셋째")));

        QuestionCandidateResponse response = service.generate(1L, req(1, 0, 0));

        assertThat(response.candidates()).extracting(QuestionCandidate::question).containsExactly("탁자 아래로 들어갈까요 둘째");
        assertThat(response.rejections()).hasSize(1);
        assertThat(response.generatedCount()).isEqualTo(3);
        assertThat(response.rejectedCount()).isEqualTo(1);
        assertThat(response.requestedCount()).isEqualTo(1);
        assertThat(response.lessonId()).isEqualTo(1L);
        assertThat(response.topic()).isEqualTo(TOPIC);
    }

    @Test
    void 요청보다_적게_나오면_있는_만큼만_돌려준다() {
        when(generator.generate(any(), any(), any())).thenReturn(List.of(goodOx("탁자 아래로 들어갈까요")));

        QuestionCandidateResponse response = service.generate(1L, req(3, 0, 0));

        assertThat(response.candidates()).hasSize(1);
        assertThat(response.requestedCount()).isEqualTo(3);
        assertThat(response.rejections()).isEmpty();
    }

    @Test
    void 같은_문제가_두_번_나오면_뒤의_것은_DUPLICATE로_뺀다() {
        when(generator.generate(any(), any(), any())).thenReturn(List.of(
                goodOx("탁자 아래로 들어갈까요"), goodOx("탁자  아래로\n들어갈까요")));

        QuestionCandidateResponse response = service.generate(1L, req(2, 0, 0));

        assertThat(response.candidates()).hasSize(1);
        assertThat(response.rejections()).singleElement()
                .satisfies(r -> assertThat(r.reason()).isEqualTo(RejectionReason.DUPLICATE));
    }

    @Test
    void 모두_탈락해도_빈_목록으로_돌려준다() {
        when(generator.generate(any(), any(), any())).thenReturn(List.of(ox("탁자 아래로 들어갈까요", "없는 인용문입니다 없는 인용문입니다")));

        QuestionCandidateResponse response = service.generate(1L, req(1, 0, 0));

        assertThat(response.candidates()).isEmpty();
        assertThat(response.rejections()).hasSize(1);
        assertThat(response.rejectedCount()).isEqualTo(1);
    }

    @Test
    void 로그에_문제_내용과_인용문과_주제를_남기지_않는다(CapturedOutput output) {
        when(generator.generate(any(), any(), any())).thenReturn(List.of(goodOx("탁자 아래로 들어갈까요")));

        service.generate(1L, req(1, 0, 0));

        String line = output.getAll().lines().filter(l -> l.contains("lessonId=")).findFirst().orElseThrow();
        assertThat(line).contains("requested=1", "generated=1", "accepted=1", "rejected=0", "generator=stub", "elapsedMs=");
        assertThat(output.getAll()).doesNotContain("탁자 아래로 들어갈까요").doesNotContain("지진으로 흔들리는").doesNotContain(TOPIC);
    }

    @Test
    void 생성기_실패는_lessonId와_원인_요약만_WARN으로_남긴다(CapturedOutput output) {
        when(generator.generate(any(), any(), any()))
                .thenThrow(new QuestionGenerationFailedException(new VertexAiException("status=400")));

        assertThatThrownBy(() -> service.generate(1L, req(1, 0, 0)))
                .isInstanceOf(QuestionGenerationFailedException.class);

        String line = output.getAll().lines().filter(l -> l.contains("lessonId=")).findFirst().orElseThrow();
        assertThat(line).contains("WARN", "status=400", "VertexAiException").doesNotContain(TOPIC);
        assertThat(output.getAll()).doesNotContain(TOPIC);
    }

    @Test
    void 검색_실패도_WARN으로_남기고_주제는_남기지_않는다(CapturedOutput output) {
        when(retriever.retrieve(TOPIC)).thenThrow(new KnowledgeBaseRetrievalException("status=503"));

        assertThatThrownBy(() -> service.generate(1L, req(1, 0, 0)))
                .isInstanceOf(QuestionGenerationFailedException.class);

        String line = output.getAll().lines().filter(l -> l.contains("lessonId=")).findFirst().orElseThrow();
        assertThat(line).contains("WARN", "status=503").doesNotContain(TOPIC);
    }

    @Test
    void AWS_서비스_오류는_오류_코드와_상태_코드만_남기고_메시지는_남기지_않는다(CapturedOutput output) {
        AwsServiceException aws = BedrockAgentRuntimeException.builder()
                .message("입력값 " + TOPIC + " 이 잘못됐다")
                .statusCode(400)
                .awsErrorDetails(AwsErrorDetails.builder().errorCode("ValidationException").build())
                .build();
        when(retriever.retrieve(TOPIC)).thenThrow(new KnowledgeBaseRetrievalException("Knowledge Base 검색에 실패했다.", aws));

        assertThatThrownBy(() -> service.generate(1L, req(1, 0, 0)))
                .isInstanceOf(QuestionGenerationFailedException.class);

        String line = output.getAll().lines().filter(l -> l.contains("lessonId=")).findFirst().orElseThrow();
        assertThat(line).contains("errorCode=ValidationException", "status=400").doesNotContain(TOPIC, "입력값");
    }

    @Test
    void AWS_클라이언트_오류는_예외_종류만_남긴다(CapturedOutput output) {
        SdkClientException client = SdkClientException.create("요청 " + TOPIC + " 을 보내지 못했다");
        when(retriever.retrieve(TOPIC)).thenThrow(new KnowledgeBaseRetrievalException("Knowledge Base 검색에 실패했다.", client));

        assertThatThrownBy(() -> service.generate(1L, req(1, 0, 0)))
                .isInstanceOf(QuestionGenerationFailedException.class);

        String line = output.getAll().lines().filter(l -> l.contains("lessonId=")).findFirst().orElseThrow();
        assertThat(line).contains("cause=SdkClientException").doesNotContain(TOPIC, "보내지 못했다");
    }
}
