package com.knuawsteam2.backend.qa;

import com.knuawsteam2.backend.global.ai.VertexAiException;
import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;
import com.knuawsteam2.backend.global.retrieval.KnowledgeBaseRetrievalException;
import com.knuawsteam2.backend.global.retrieval.KnowledgeBaseRetriever;
import com.knuawsteam2.backend.global.retrieval.RetrievedChunk;
import com.knuawsteam2.backend.account.ChildRepository;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.awscore.exception.AwsServiceException;

/**
 * 아이 질문에 행동요령 근거로 답한다. 아무것도 저장하지 않고, 로그에는 질문, 답, 인용 문장을 남기지 않는다.
 */
@Slf4j
@Service
public class QaService {

    private final ChildRepository childRepository;
    private final KnowledgeBaseRetriever retriever;
    private final ObjectProvider<QaAnswerGenerator> generatorProvider;
    private final QaEvidenceSelector selector;
    private final QaAiProperties properties;

    public QaService(
            ChildRepository childRepository,
            KnowledgeBaseRetriever retriever,
            ObjectProvider<QaAnswerGenerator> generatorProvider,
            QaEvidenceSelector selector,
            QaAiProperties properties) {
        this.childRepository = childRepository;
        this.retriever = retriever;
        this.generatorProvider = generatorProvider;
        this.selector = selector;
        this.properties = properties;
    }

    // 검색과 생성에 시간이 걸리므로 트랜잭션을 잡지 않는다. 아이는 한 번 읽기만 한다.
    public QaResponse ask(Long childId, String question) {
        long start = System.nanoTime();
        childRepository.findById(childId).orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
        QaAnswerGenerator generator = generatorProvider.getIfAvailable();
        if (generator == null) {
            throw new QaUnavailableException();
        }

        List<RetrievedChunk> retrieved;
        try {
            retrieved = retriever.retrieve(question);
        } catch (RuntimeException e) {
            logFailure("retriever", e);
            throw new QaAnswerFailedException(e);
        }
        if (retrieved == null || retrieved.isEmpty()) {
            return notGrounded(NotGroundedReason.NO_CHUNKS, 0, null, start);
        }
        double topScore = retrieved.stream().mapToDouble(RetrievedChunk::score).max().orElse(0);
        List<RetrievedChunk> chunks =
                retrieved.stream().filter(c -> c.score() >= properties.minScore()).toList();
        if (chunks.isEmpty()) {
            return notGrounded(NotGroundedReason.LOW_SCORE, retrieved.size(), topScore, start);
        }

        QaDraft draft;
        try {
            draft = generator.generate(question, chunks);
        } catch (QaAnswerFailedException e) {
            logFailure(generator.name(), e);
            throw e;
        } catch (RuntimeException e) {
            logFailure(generator.name(), e);
            throw new QaAnswerFailedException(e);
        }

        QaEvidenceSelector.Result result = selector.select(draft, chunks);
        QaResponse response = result.response();
        log.info("qa answered grounded={} reason={} chunks={} topScore={} sources={} droppedByCap={} elapsedMs={}",
                response.grounded(), result.reason(), chunks.size(), topScore,
                response.sources().stream().map(QaSource::fileName).toList(), result.droppedByCap(),
                elapsedMs(start));
        return response;
    }

    private QaResponse notGrounded(NotGroundedReason reason, int chunks, Double topScore, long start) {
        log.info("qa answered grounded={} reason={} chunks={} topScore={} sources={} droppedByCap={} elapsedMs={}",
                false, reason, chunks, topScore, List.of(), 0, elapsedMs(start));
        return QaResponse.notGrounded();
    }

    private static long elapsedMs(long start) {
        return (System.nanoTime() - start) / 1_000_000;
    }

    private static void logFailure(String component, Throwable failure) {
        Throwable root = failure;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String summary = root.getClass().getSimpleName();
        if (root instanceof AwsServiceException aws) {
            String errorCode = aws.awsErrorDetails() == null ? null : aws.awsErrorDetails().errorCode();
            summary += ": errorCode=" + errorCode + " status=" + aws.statusCode();
        } else if ((root instanceof VertexAiException || root instanceof KnowledgeBaseRetrievalException)
                && root.getMessage() != null) {
            summary += ": " + root.getMessage();
        }
        log.warn("qa 답변 실패 component={} cause={}", component, summary);
    }
}
