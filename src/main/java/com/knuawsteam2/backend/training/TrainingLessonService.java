package com.knuawsteam2.backend.training;

import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 아이가 선택한 레슨의 문제 목록(정답, 해설 포함)을 조회한다.
 * 잠긴(LOCKED) 레슨의 직접 호출을 막고, 정답 위치가 드러나지 않게 보기를 섞어 내려준다.
 */
@Service
@Transactional(readOnly = true)
public class TrainingLessonService {

    private static final int MAX_ORDERING_SHUFFLE_ATTEMPTS = 10;

    private final ChildRepository childRepository;
    private final TrainingLessonRepository trainingLessonRepository;
    private final TrainingLessonCompletionRepository trainingLessonCompletionRepository;
    private final TrainingQuestionRepository trainingQuestionRepository;
    private final Supplier<RandomGenerator> randomSupplier;

    @Autowired
    public TrainingLessonService(
            ChildRepository childRepository,
            TrainingLessonRepository trainingLessonRepository,
            TrainingLessonCompletionRepository trainingLessonCompletionRepository,
            TrainingQuestionRepository trainingQuestionRepository) {
        this(
                childRepository,
                trainingLessonRepository,
                trainingLessonCompletionRepository,
                trainingQuestionRepository,
                ThreadLocalRandom::current);
    }

    TrainingLessonService(
            ChildRepository childRepository,
            TrainingLessonRepository trainingLessonRepository,
            TrainingLessonCompletionRepository trainingLessonCompletionRepository,
            TrainingQuestionRepository trainingQuestionRepository,
            Supplier<RandomGenerator> randomSupplier) {
        this.childRepository = childRepository;
        this.trainingLessonRepository = trainingLessonRepository;
        this.trainingLessonCompletionRepository = trainingLessonCompletionRepository;
        this.trainingQuestionRepository = trainingQuestionRepository;
        this.randomSupplier = randomSupplier;
    }

    public TrainingLessonDetailResponse getLesson(Long childId, Long lessonId) {
        if (!childRepository.existsById(childId)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        TrainingLesson lesson = trainingLessonRepository.findWithSectionById(lessonId)
                .orElseThrow(LessonNotFoundException::new);

        TrainingSection section = lesson.getSection();
        List<TrainingLesson> sectionLessons =
                trainingLessonRepository.findAllBySectionIdOrderByStepAsc(section.getId());
        Set<Long> completedLessonIds = trainingLessonCompletionRepository.findCompletedLessonIdsByChildId(childId);
        Map<Long, LessonStatus> statuses = TrainingPathService.resolveSectionStatuses(sectionLessons, completedLessonIds);
        LessonStatus status = statuses.get(lesson.getId());
        if (status == LessonStatus.LOCKED) {
            throw new LessonLockedException();
        }

        List<TrainingQuestionResponse> questions = trainingQuestionRepository
                .findAllByLessonIdOrderByQuestionOrderAsc(lesson.getId())
                .stream()
                .map(this::toQuestionResponse)
                .toList();

        return new TrainingLessonDetailResponse(
                lesson.getId(),
                section.getId(),
                section.getCode(),
                lesson.getStep(),
                lesson.getTitle(),
                status,
                questions);
    }

    private TrainingQuestionResponse toQuestionResponse(TrainingQuestion question) {
        List<String> options = prepareOptions(question);
        return new TrainingQuestionResponse(
                question.getId(),
                question.getQuestionOrder(),
                question.getType(),
                question.getQuestion(),
                options,
                List.copyOf(question.getAnswer()),
                question.getExplanation());
    }

    private List<String> prepareOptions(TrainingQuestion question) {
        List<String> sourceOptions = question.getOptions();
        if (question.getType() == QuestionType.OX) {
            return List.copyOf(sourceOptions);
        }

        RandomGenerator random = randomSupplier.get();
        List<String> shuffled = new ArrayList<>(sourceOptions);

        if (question.getType() == QuestionType.MULTIPLE_CHOICE) {
            Collections.shuffle(shuffled, random);
            return List.copyOf(shuffled);
        }

        // ORDERING: 보기를 섞되 정답 순서와 우연히 같아지지 않게 보장한다.
        List<String> answer = question.getAnswer();
        boolean canDifferFromAnswer = shuffled.stream().distinct().count() >= 2;
        for (int attempt = 0; attempt < MAX_ORDERING_SHUFFLE_ATTEMPTS; attempt++) {
            Collections.shuffle(shuffled, random);
            if (!canDifferFromAnswer || !shuffled.equals(answer)) {
                return List.copyOf(shuffled);
            }
        }
        if (canDifferFromAnswer && shuffled.equals(answer)) {
            Collections.rotate(shuffled, 1);
        }
        return List.copyOf(shuffled);
    }
}
