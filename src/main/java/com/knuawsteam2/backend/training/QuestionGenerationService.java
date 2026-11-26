package com.knuawsteam2.backend.training;

import com.knuawsteam2.backend.global.ai.VertexAiException;
import com.knuawsteam2.backend.global.retrieval.KnowledgeBaseRetrievalException;
import com.knuawsteam2.backend.global.retrieval.KnowledgeBaseRetriever;
import com.knuawsteam2.backend.global.retrieval.RetrievedChunk;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.awscore.exception.AwsServiceException;

/** 레슨 주제로 근거를 찾고 문제 후보를 만들어 검증한다. 아무것도 저장하지 않는다. 로그에는 개수와 이름만 남긴다. */
@Slf4j
@Service
public class QuestionGenerationService {

    private final TrainingLessonRepository lessonRepository;
    private final KnowledgeBaseRetriever retriever;
    private final ObjectProvider<QuestionGenerator> generatorProvider;
    private final QuestionCandidateValidator validator;
    private final QuizAiProperties properties;

    public QuestionGenerationService(
            TrainingLessonRepository lessonRepository,
            KnowledgeBaseRetriever retriever,
            ObjectProvider<QuestionGenerator> generatorProvider,
            QuestionCandidateValidator validator,
            QuizAiProperties properties) {
        this.lessonRepository = lessonRepository;
        this.retriever = retriever;
        this.generatorProvider = generatorProvider;
        this.validator = validator;
        this.properties = properties;
    }

    // 생성에 수십 초 걸리므로 트랜잭션을 잡지 않는다. 레슨은 한 번 읽기만 한다.
    public QuestionCandidateResponse generate(Long lessonId, QuestionCandidateRequest request) {
        long start = System.nanoTime();
        QuestionCounts counts = request.toCounts();
        checkCounts(counts);
        QuestionGenerator generator = generatorProvider.getIfAvailable();
        if (generator == null) {
            throw new QuestionGenerationUnavailableException();
        }
        TrainingLesson lesson = lessonRepository.findWithSectionById(lessonId)
                .orElseThrow(LessonNotFoundException::new);

        List<RetrievedChunk> chunks;
        try {
            chunks = retriever.retrieve(lesson.getTopic());
        } catch (KnowledgeBaseRetrievalException e) {
            logFailure(lessonId, "retriever", e);
            throw new QuestionGenerationFailedException(e);
        }
        if (chunks == null || chunks.isEmpty()) {
            throw new GroundingNotFoundException();
        }

        List<GeneratedQuestion> generated;
        try {
            generated = generator.generate(lesson.getTopic(), counts, chunks);
        } catch (QuestionGenerationFailedException e) {
            logFailure(lessonId, generator.name(), e);
            throw e;
        }
        List<QuestionCandidate> candidates = new ArrayList<>();
        List<QuestionCandidateResponse.Rejection> rejections = new ArrayList<>();
        Map<QuestionType, Integer> acceptedByType = new EnumMap<>(QuestionType.class);
        Set<String> seen = new HashSet<>();
        for (GeneratedQuestion question : generated) {
            QuestionType type = question == null ? null : question.type();
            if (type != null && acceptedByType.getOrDefault(type, 0) >= counts.of(type)) {
                continue;
            }
            QuestionCheckResult result = validator.check(question, chunks);
            if (!result.isAccepted()) {
                rejections.add(new QuestionCandidateResponse.Rejection(type, result.reason()));
                continue;
            }
            QuestionCandidate candidate = result.candidate();
            if (!seen.add(QuestionCandidateValidator.normalizeForMatch(candidate.question()))) {
                rejections.add(new QuestionCandidateResponse.Rejection(type, RejectionReason.DUPLICATE));
                continue;
            }
            candidates.add(candidate);
            acceptedByType.merge(type, 1, Integer::sum);
        }

        log.info("훈련 문제 후보 생성 lessonId={} requested={} generated={} accepted={} rejected={} generator={} elapsedMs={}",
                lessonId, counts.total(), generated.size(), candidates.size(), rejections.size(),
                generator.name(), (System.nanoTime() - start) / 1_000_000);
        return new QuestionCandidateResponse(
                lessonId, lesson.getTopic(), counts.total(), generated.size(), rejections.size(), candidates, rejections);
    }

    /**
     * 원인 종류만 남긴다. 주제와 문제, 인용문, 근거 본문은 남기지 않는다.
     * 메시지는 우리가 정한 고정 문구(VertexAiException, KnowledgeBaseRetrievalException)만 쓴다.
     * AWS 예외 메시지에는 요청 값이 섞일 수 있어서, 서비스 오류는 오류 코드와 상태 코드만, 그 밖의 SDK 오류는 종류만 남긴다.
     */
    private static void logFailure(Long lessonId, String generatorName, Throwable failure) {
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
        log.warn("훈련 문제 후보 생성 실패 lessonId={} generator={} cause={}", lessonId, generatorName, summary);
    }

    private void checkCounts(QuestionCounts counts) {
        int maxPerType = properties.maxPerType();
        for (QuestionType type : QuestionType.values()) {
            int count = counts.of(type);
            if (count < 0 || count > maxPerType) {
                throw new InvalidQuestionCountException();
            }
        }
        if (counts.total() < 1 || counts.total() > properties.maxTotalQuestions()) {
            throw new InvalidQuestionCountException();
        }
    }
}
