package com.knuawsteam2.backend.training;

import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 아이별 훈련 학습 경로(섹션 목록, 진행률, 레슨별 상태)를 조회한다.
 * 섹션·레슨·완료 레슨 id를 각각 한 번씩 조회한 뒤 메모리에서 조립해 N+1 쿼리를 막는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TrainingPathService {

    private final ChildRepository childRepository;
    private final TrainingSectionRepository trainingSectionRepository;
    private final TrainingLessonRepository trainingLessonRepository;
    private final TrainingLessonCompletionRepository trainingLessonCompletionRepository;

    public List<TrainingSectionResponse> getSections(Long childId) {
        if (!childRepository.existsById(childId)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        List<TrainingSection> sections = trainingSectionRepository.findAllByOrderByDisplayOrderAsc();
        Map<Long, List<TrainingLesson>> lessonsBySectionId = trainingLessonRepository
                .findAllByOrderBySectionIdAscStepAsc()
                .stream()
                .collect(Collectors.groupingBy(lesson -> lesson.getSection().getId()));
        Set<Long> completedLessonIds = trainingLessonCompletionRepository.findCompletedLessonIdsByChildId(childId);

        return sections.stream()
                .map(section -> toSectionResponse(
                        section,
                        lessonsBySectionId.getOrDefault(section.getId(), List.of()),
                        completedLessonIds))
                .toList();
    }

    /**
     * 한 섹션 안의 레슨 목록(step 오름차순)에 대해 아이의 완료 기록을 바탕으로 각 레슨 상태를 계산한다.
     * 완료한 레슨은 COMPLETED, 아직 완료하지 않은 레슨 중 가장 앞선 단계는 AVAILABLE, 나머지는 LOCKED다.
     */
    static Map<Long, LessonStatus> resolveSectionStatuses(
            List<TrainingLesson> lessonsInStepOrder, Set<Long> completedLessonIds) {
        Map<Long, LessonStatus> statuses = new LinkedHashMap<>(lessonsInStepOrder.size());
        boolean foundAvailable = false;

        for (TrainingLesson lesson : lessonsInStepOrder) {
            if (completedLessonIds.contains(lesson.getId())) {
                statuses.put(lesson.getId(), LessonStatus.COMPLETED);
            } else if (!foundAvailable) {
                statuses.put(lesson.getId(), LessonStatus.AVAILABLE);
                foundAvailable = true;
            } else {
                statuses.put(lesson.getId(), LessonStatus.LOCKED);
            }
        }
        return statuses;
    }

    private TrainingSectionResponse toSectionResponse(
            TrainingSection section,
            List<TrainingLesson> lessons,
            Set<Long> completedLessonIds) {
        Map<Long, LessonStatus> statuses = resolveSectionStatuses(lessons, completedLessonIds);
        int completedCount = 0;
        List<TrainingLessonSummaryResponse> lessonResponses = new ArrayList<>(lessons.size());

        for (TrainingLesson lesson : lessons) {
            LessonStatus status = statuses.get(lesson.getId());
            if (status == LessonStatus.COMPLETED) {
                completedCount++;
            }
            lessonResponses.add(TrainingLessonSummaryResponse.of(lesson, status));
        }

        return new TrainingSectionResponse(
                section.getId(),
                section.getCode(),
                section.getTitle(),
                section.getDisasterGroup(),
                section.getDisplayOrder(),
                completedCount,
                lessons.size(),
                List.copyOf(lessonResponses));
    }
}
