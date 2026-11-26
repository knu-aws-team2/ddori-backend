package com.knuawsteam2.backend.qa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;
import com.knuawsteam2.backend.global.retrieval.ActionGuideCatalog;
import com.knuawsteam2.backend.global.retrieval.ActionGuideSection;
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
    QaService service;

    @BeforeEach
    void setUp() {
        when(childRepository.findById(1L)).thenReturn(Optional.of(mock(Child.class)));
        when(generatorProvider.getIfAvailable()).thenReturn(generator);
        when(generator.name()).thenReturn("stub");
        QaAiProperties properties = new QaAiProperties(null, null, null, null, null, null, null, null, null);
        ActionGuideCatalog catalog = new ActionGuideCatalog(
                List.of(new ActionGuideSection("earthquake.md", "지진 국민행동요령", "https://eq", "h", "t")));
        service = new QaService(childRepository, retriever, generatorProvider,
                new QaEvidenceSelector(properties, catalog), properties);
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
        assertThat(output.getAll()).contains("grounded=true").contains("earthquake.md").contains("droppedByCap=0");
        assertThat(output.getAll()).doesNotContain(QUESTION).doesNotContain(ANSWER).doesNotContain(QUOTE);
    }
}
