package com.knuawsteam2.backend.training;

import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;
import java.time.Instant;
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
 * 섹션·레슨·완료 레슨 id·섹션별 마지막 완료 시각을 각각 한 번씩 조회한 뒤 메모리에서 조립해 N+1 쿼리를 막는다.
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
        Map<Long, Instant> lastCompletedAtBySectionId = trainingLessonCompletionRepository
                .findLastCompletionsByChildId(childId)
                .stream()
                .collect(Collectors.toMap(SectionLastCompletion::sectionId, SectionLastCompletion::lastCompletedAt));

        return sections.stream()
                .map(section -> toSectionResponse(
                        section,
                        lessonsBySectionId.getOrDefault(section.getId(), List.of()),
                        completedLessonIds,
                        lastCompletedAtBySectionId.get(section.getId())))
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

    /**
     * 아이가 섹션을 다 끝낸 뒤 더해진 레슨인지 판단한다.
     * 레슨은 단계 순서대로만 끝낼 수 있고 새 레슨은 늘 마지막 단계 다음에 붙으므로,
     * 그 섹션에서 마지막으로 끝낸 시각보다 나중에 만들어진 레슨은 아이가 섹션을 다 끝낸 뒤 생긴 레슨이다.
     * 섹션에서 끝낸 레슨이 없으면(lastCompletedAt == null) 새 레슨이 아니라 처음 시작하는 것이므로 false다.
     * 끝낸 레슨은 시각과 상관없이 false다. 서버 시계가 어긋나 생성 시각이 완료 시각보다 늦게 찍혀도 새 레슨으로 보이지 않게 한다.
     */
    static boolean isNewLesson(TrainingLesson lesson, LessonStatus status, Instant lastCompletedAt) {
        return status != LessonStatus.COMPLETED
                && lastCompletedAt != null
                && lesson.getCreatedAt().isAfter(lastCompletedAt);
    }

    private TrainingSectionResponse toSectionResponse(
            TrainingSection section,
            List<TrainingLesson> lessons,
            Set<Long> completedLessonIds,
            Instant lastCompletedAt) {
        Map<Long, LessonStatus> statuses = resolveSectionStatuses(lessons, completedLessonIds);
        int completedCount = 0;
        List<TrainingLessonSummaryResponse> lessonResponses = new ArrayList<>(lessons.size());

        for (TrainingLesson lesson : lessons) {
            LessonStatus status = statuses.get(lesson.getId());
            if (status == LessonStatus.COMPLETED) {
                completedCount++;
            }
            boolean isNew = isNewLesson(lesson, status, lastCompletedAt);
            lessonResponses.add(TrainingLessonSummaryResponse.of(lesson, status, isNew));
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
