package com.knuawsteam2.backend.training;

import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;
import java.util.ArrayList;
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

    private TrainingSectionResponse toSectionResponse(
            TrainingSection section,
            List<TrainingLesson> lessons,
            Set<Long> completedLessonIds) {
        int completedCount = 0;
        boolean foundAvailable = false;
        List<TrainingLessonSummaryResponse> lessonResponses = new ArrayList<>(lessons.size());

        for (TrainingLesson lesson : lessons) {
            LessonStatus status;
            if (completedLessonIds.contains(lesson.getId())) {
                status = LessonStatus.COMPLETED;
                completedCount++;
            } else if (!foundAvailable) {
                status = LessonStatus.AVAILABLE;
                foundAvailable = true;
            } else {
                status = LessonStatus.LOCKED;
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
