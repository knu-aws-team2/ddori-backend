package com.knuawsteam2.backend.training;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관리자 화면의 섹션·레슨 목록을 보여 주고, 검수한 레슨과 문제 4개를 한 번에 저장한다.
 * 문제는 후보 생성 때와 같은 규칙으로 형식과 출처를 다시 검사한다. 관리자가 고친 문제도 같다.
 * 로그에는 id와 개수만 남기고 제목, 주제, 문제 내용은 남기지 않는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminLessonService {

    private final TrainingSectionRepository sectionRepository;
    private final TrainingLessonRepository lessonRepository;
    private final TrainingQuestionRepository questionRepository;
    private final QuestionCandidateValidator validator;
    private final QuestionSourceVerifier sourceVerifier;
    private final AdminTopicSuggestionCatalog topicSuggestionCatalog;

    /** 섹션과 레슨을 각각 한 번씩 읽어 메모리에서 묶는다. 섹션마다 레슨을 따로 읽지 않는다(N+1 방지). */
    @Transactional(readOnly = true)
    public List<AdminSectionResponse> getSections() {
        Map<Long, List<TrainingLesson>> lessonsBySectionId = lessonRepository.findAllByOrderBySectionIdAscStepAsc()
                .stream()
                .collect(Collectors.groupingBy(lesson -> lesson.getSection().getId()));
        return sectionRepository.findAllByOrderByDisplayOrderAsc().stream()
                .map(section -> AdminSectionResponse.of(
                        section, lessonsBySectionId.getOrDefault(section.getId(), List.of())))
                .toList();
    }

    /**
     * 섹션에 연결된 행동요령 원문의 추천 주제 목록을 돌려준다.
     * 이미 이 섹션의 레슨 주제로 쓴 항목은 공백·정규화 차이를 무시하고 같은지 비교해 {@code used: true}로 표시한다.
     */
    @Transactional(readOnly = true)
    public List<AdminTopicSuggestionResponse> getTopicSuggestions(Long sectionId) {
        TrainingSection section = sectionRepository.findById(sectionId)
                .orElseThrow(SectionNotFoundException::new);
        Set<String> usedTopics = lessonRepository.findAllBySectionIdOrderByStepAsc(section.getId()).stream()
                .map(lesson -> QuestionCandidateValidator.normalizeForMatch(lesson.getTopic()))
                .collect(Collectors.toSet());
        return topicSuggestionCatalog.suggestionsFor(section.getCode()).stream()
                .map(entry -> new AdminTopicSuggestionResponse(
                        entry.topic(),
                        entry.sourceId(),
                        isUsed(entry, usedTopics)))
                .toList();
    }

    private static boolean isUsed(AdminTopicSuggestionCatalog.Entry entry, Set<String> usedTopics) {
        return usedTopics.contains(QuestionCandidateValidator.normalizeForMatch(entry.topic()))
                || usedTopics.contains(QuestionCandidateValidator.normalizeForMatch(entry.sourceHeading()));
    }

    @Transactional
    public AdminLessonResponse create(AdminLessonCreateRequest request) {
        // 문제 검사는 DB를 쓰지 않으므로 먼저 해서, 실패하면 섹션을 잠그지 않고 바로 돌려보낸다.
        checkQuestions(request.questions());

        // 섹션 행을 잠근다. 같은 섹션에 동시에 저장하는 다른 요청은 이 트랜잭션이 끝날 때까지 기다린다.
        Long sectionId = sectionRepository.lockById(request.sectionId()).orElseThrow(SectionNotFoundException::new);
        TrainingSection section = sectionRepository.findById(sectionId).orElseThrow(SectionNotFoundException::new);
        int step = lessonRepository.findMaxStepBySectionId(section.getId()) + 1;
        TrainingLesson lesson = lessonRepository.save(
                new TrainingLesson(section, step, request.title().strip(), request.topic().strip()));

        List<TrainingQuestion> questions = new ArrayList<>();
        for (int i = 0; i < request.questions().size(); i++) {
            AdminQuestionRequest q = request.questions().get(i);
            // 순서 맞추기는 보기를 올바른 순서로 저장하고, 아이에게 내려줄 때 섞는다. (ADR 0002)
            List<String> options = q.type() == QuestionType.ORDERING ? q.answer() : q.options();
            questions.add(new TrainingQuestion(
                    lesson, i + 1, q.type(), q.question(), options, q.answer(),
                    q.explanation(), q.sourceId(), q.sourceQuote()));
        }
        questionRepository.saveAll(questions);

        log.info("훈련 레슨 저장 lessonId={} sectionId={} step={} acceptedQuestions={}",
                lesson.getId(), section.getId(), step, questions.size());
        return AdminLessonResponse.of(lesson, questions.size());
    }

    private void checkQuestions(List<AdminQuestionRequest> questions) {
        List<InvalidQuestionException.Rejection> rejections = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < questions.size(); i++) {
            AdminQuestionRequest q = questions.get(i);
            Optional<RejectionReason> reason = validator
                    .checkContent(q.type(), q.question(), q.options(), q.answer(), q.explanation())
                    .or(() -> sourceVerifier.verify(q.type(), q.sourceId(), q.sourceQuote()));
            if (reason.isEmpty() && !seen.add(QuestionCandidateValidator.normalizeForMatch(q.question()))) {
                reason = Optional.of(RejectionReason.DUPLICATE);
            }
            int index = i;
            reason.ifPresent(r -> rejections.add(new InvalidQuestionException.Rejection(index, q.type(), r)));
        }
        if (!rejections.isEmpty()) {
            throw new InvalidQuestionException(rejections);
        }
    }
}
