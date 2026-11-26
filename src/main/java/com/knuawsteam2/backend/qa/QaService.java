package com.knuawsteam2.backend.qa;

import com.knuawsteam2.backend.global.ai.VertexAiException;
import com.knuawsteam2.backend.global.aws.AwsBedrockProperties;
import com.knuawsteam2.backend.global.aws.BedrockGuardrailClient;
import com.knuawsteam2.backend.global.aws.GuardrailCheckException;
import com.knuawsteam2.backend.global.aws.GuardrailRef;
import com.knuawsteam2.backend.global.aws.GuardrailResult;
import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;
import com.knuawsteam2.backend.global.retrieval.FakeKnowledgeBaseRetriever;
import com.knuawsteam2.backend.global.retrieval.KnowledgeBaseRetrievalException;
import com.knuawsteam2.backend.global.retrieval.KnowledgeBaseRetriever;
import com.knuawsteam2.backend.global.retrieval.RetrievedChunk;
import com.knuawsteam2.backend.account.ChildRepository;
import java.util.List;
import java.util.stream.Collectors;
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
    private final ObjectProvider<BedrockGuardrailClient> guardrailProvider;
    private final ObjectProvider<AwsBedrockProperties> bedrockPropertiesProvider;

    public QaService(
            ChildRepository childRepository,
            KnowledgeBaseRetriever retriever,
            ObjectProvider<QaAnswerGenerator> generatorProvider,
            QaEvidenceSelector selector,
            QaAiProperties properties,
            ObjectProvider<BedrockGuardrailClient> guardrailProvider,
            ObjectProvider<AwsBedrockProperties> bedrockPropertiesProvider) {
        this.childRepository = childRepository;
        this.retriever = retriever;
        this.generatorProvider = generatorProvider;
        this.selector = selector;
        this.properties = properties;
        this.guardrailProvider = guardrailProvider;
        this.bedrockPropertiesProvider = bedrockPropertiesProvider;
    }

    // 검색과 생성에 시간이 걸리므로 트랜잭션을 잡지 않는다. 아이는 한 번 읽기만 한다.
    public QaResponse ask(Long childId, String question) {
        long start = System.nanoTime();
        childRepository.findById(childId).orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
        QaAnswerGenerator generator = generatorProvider.getIfAvailable();
        if (generator == null) {
            throw new QaUnavailableException();
        }
        GuardrailRef guardrailRef = qaGuardrail();
        BedrockGuardrailClient guardrail = guardrailProvider.getIfAvailable();
        if (guardrailRequired() && (guardrailRef == null || guardrail == null)) {
            log.warn("qa 답변 불가 component=guardrail cause=QA_GUARDRAIL_ID 미설정");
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
        } catch (QaAnswerBlockedException e) {
            return notGrounded(NotGroundedReason.SAFETY_BLOCKED, chunks.size(), topScore, start);
        } catch (QaAnswerFailedException e) {
            logFailure(generator.name(), e);
            throw e;
        } catch (RuntimeException e) {
            logFailure(generator.name(), e);
            throw new QaAnswerFailedException(e);
        }

        QaEvidenceSelector.Result result = selector.select(draft, chunks);
        QaResponse response = result.response();
        boolean guardrailChecked = false;
        if (response.grounded() && guardrailRef != null && guardrail != null) {
            String groundingSource = result.selectedChunks().stream().map(RetrievedChunk::text).collect(
                    Collectors.joining("\n\n"));
            GuardrailResult check;
            try {
                check = guardrail.checkGrounded(guardrailRef, groundingSource, question, response.answer());
            } catch (GuardrailCheckException e) {
                logFailure("guardrail", e);
                throw new QaAnswerFailedException(e);
            }
            if (check.blocked()) {
                return notGrounded(NotGroundedReason.GUARDRAIL_BLOCKED, chunks.size(), topScore, start,
                        check.reasons());
            }
            guardrailChecked = true;
        }
        log.info("qa answered grounded={} reason={} chunks={} topScore={} sources={} droppedByCap={} guardrail={} "
                        + "elapsedMs={}",
                response.grounded(), result.reason(), chunks.size(), topScore,
                response.sources().stream().map(QaSource::fileName).toList(), result.droppedByCap(),
                guardrailChecked, elapsedMs(start));
        return response;
    }

    /** Bedrock KB 환경에서는 Q&A Guardrail이 필수다. 로컬 fake 검색기나 Bedrock 꺼짐일 때만 검사를 건너뛴다. */
    private boolean guardrailRequired() {
        AwsBedrockProperties bedrock = bedrockPropertiesProvider.getIfAvailable();
        return bedrock != null && bedrock.enabled() && !(retriever instanceof FakeKnowledgeBaseRetriever);
    }

    /** Q&A Guardrail가 설정돼 있으면 그 참조, 아니면 null. */
    private GuardrailRef qaGuardrail() {
        AwsBedrockProperties bedrock = bedrockPropertiesProvider.getIfAvailable();
        if (bedrock == null) {
            return null;
        }
        GuardrailRef ref = bedrock.guardrails().qa();
        return ref.configured() ? ref : null;
    }

    private QaResponse notGrounded(NotGroundedReason reason, int chunks, Double topScore, long start) {
        return notGrounded(reason, chunks, topScore, start, List.of());
    }

    private QaResponse notGrounded(NotGroundedReason reason, int chunks, Double topScore, long start,
            List<String> blockedBy) {
        log.info("qa answered grounded={} reason={} chunks={} topScore={} sources={} droppedByCap={} "
                        + "blockedBy={} elapsedMs={}",
                false, reason, chunks, topScore, List.of(), 0, blockedBy, elapsedMs(start));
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
