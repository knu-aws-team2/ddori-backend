package com.knuawsteam2.backend.training;

import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 아이의 레슨 완료를 처리한다.
 * 아이 행을 먼저 잠가 연타·동시 요청에서도 완료 기록, 포인트, 배지가 한 번만 반영되도록 직렬화한다.
 */
@Service
@RequiredArgsConstructor
public class TrainingCompletionService {

    private final ChildRepository childRepository;
    private final TrainingLessonRepository trainingLessonRepository;
    private final TrainingQuestionRepository trainingQuestionRepository;
    private final TrainingLessonCompletionRepository trainingLessonCompletionRepository;
    private final TrainingWrongAnswerRepository trainingWrongAnswerRepository;
    private final BadgeRepository badgeRepository;
    private final ChildBadgeRepository childBadgeRepository;

    @Transactional
    public CompleteLessonResponse complete(Long childId, Long lessonId, CompleteLessonRequest request) {
        Child child = childRepository.findForUpdateById(childId)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));

        TrainingLesson lesson = trainingLessonRepository.findWithSectionById(lessonId)
                .orElseThrow(LessonNotFoundException::new);

        TrainingSection section = lesson.getSection();
        List<TrainingLesson> sectionLessons =
                trainingLessonRepository.findAllBySectionIdOrderByStepAsc(section.getId());
        Set<Long> completedLessonIds =
                new HashSet<>(trainingLessonCompletionRepository.findCompletedLessonIdsByChildId(childId));
        Map<Long, LessonStatus> statusesBefore =
                TrainingPathService.resolveSectionStatuses(sectionLessons, completedLessonIds);
        LessonStatus currentStatus = statusesBefore.get(lesson.getId());
        if (currentStatus == LessonStatus.LOCKED) {
            throw new LessonLockedException();
        }

        Set<Long> uniqueWrongQuestionIds = new LinkedHashSet<>(request.wrongQuestionIds());
        Map<Long, TrainingQuestion> questionsById = Map.of();
        if (!uniqueWrongQuestionIds.isEmpty()) {
            questionsById = trainingQuestionRepository.findAllByLessonIdOrderByQuestionOrderAsc(lesson.getId()).stream()
                    .collect(Collectors.toMap(TrainingQuestion::getId, Function.identity()));
            if (!questionsById.keySet().containsAll(uniqueWrongQuestionIds)) {
                throw new BusinessException(ErrorCode.INVALID_INPUT);
            }
        }

        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        int pointsBefore = trainingLessonCompletionRepository.sumPointsEarnedByChildId(childId);
        TrainingLevel levelBefore = TrainingRewardPolicy.calculateLevel(pointsBefore);

        boolean alreadyCompleted = currentStatus == LessonStatus.COMPLETED;
        int pointsEarned = 0;
        if (!alreadyCompleted) {
            pointsEarned = TrainingRewardPolicy.calculatePoints(uniqueWrongQuestionIds.size());
            trainingLessonCompletionRepository.saveAndFlush(
                    new TrainingLessonCompletion(child, lesson, pointsEarned, now));
            completedLessonIds.add(lesson.getId());
        }

        recordWrongAnswers(child, uniqueWrongQuestionIds, questionsById, now);

        int totalPoints = trainingLessonCompletionRepository.sumPointsEarnedByChildId(childId);
        TrainingLevel levelAfter = TrainingRewardPolicy.calculateLevel(totalPoints);
        boolean leveledUp = levelAfter.level() > levelBefore.level();

        Map<Long, LessonStatus> statusesAfter =
                TrainingPathService.resolveSectionStatuses(sectionLessons, completedLessonIds);
        Long nextLessonId = statusesAfter.entrySet().stream()
                .filter(entry -> entry.getValue() == LessonStatus.AVAILABLE)
                .map(Map.Entry::getKey)
                .findFirst()
                .orElse(null);

        EarnedBadgeResponse newBadge = alreadyCompleted
                ? null
                : evaluateAndGrantBadge(child, section, sectionLessons, completedLessonIds, now);

        return new CompleteLessonResponse(
                lesson.getId(),
                alreadyCompleted,
                pointsEarned,
                totalPoints,
                levelAfter.level(),
                levelAfter.title(),
                leveledUp,
                nextLessonId,
                newBadge);
    }

    private void recordWrongAnswers(
            Child child,
            Set<Long> uniqueWrongQuestionIds,
            Map<Long, TrainingQuestion> questionsById,
            Instant now) {
        if (uniqueWrongQuestionIds.isEmpty()) {
            return;
        }
        Map<Long, TrainingWrongAnswer> existingByQuestionId = trainingWrongAnswerRepository
                .findAllByChildIdAndQuestionIdIn(child.getId(), uniqueWrongQuestionIds)
                .stream()
                .collect(Collectors.toMap(wa -> wa.getQuestion().getId(), Function.identity()));

        for (Long questionId : uniqueWrongQuestionIds) {
            TrainingWrongAnswer existing = existingByQuestionId.get(questionId);
            if (existing != null) {
                existing.recordAgain(now);
            } else {
                trainingWrongAnswerRepository.save(
                        new TrainingWrongAnswer(child, questionsById.get(questionId), now));
            }
        }
    }

    private EarnedBadgeResponse evaluateAndGrantBadge(
            Child child,
            TrainingSection section,
            List<TrainingLesson> sectionLessons,
            Set<Long> completedLessonIds,
            Instant now) {
        // 1. 생애 첫 훈련 1개 완료 배지(준비 새싹)
        Badge firstBadge = badgeRepository.findByCode(TrainingRewardPolicy.FIRST_TRAINING_BADGE_CODE)
                .orElse(null);
        if (firstBadge != null
                && completedLessonIds.size() >= firstBadge.getRequiredLessonCount()
                && !childBadgeRepository.existsByChildIdAndBadgeId(child.getId(), firstBadge.getId())) {
            childBadgeRepository.save(new ChildBadge(child, firstBadge, now));
            return EarnedBadgeResponse.from(firstBadge);
        }

        // 2. 재난 섹션별 마일스톤 배지(해당 섹션 레슨 3개 완료)
        Badge sectionBadge = badgeRepository.findBySectionId(section.getId()).orElse(null);
        if (sectionBadge != null) {
            long sectionCompletedCount = sectionLessons.stream()
                    .filter(lesson -> completedLessonIds.contains(lesson.getId()))
                    .count();
            if (sectionCompletedCount >= sectionBadge.getRequiredLessonCount()
                    && !childBadgeRepository.existsByChildIdAndBadgeId(child.getId(), sectionBadge.getId())) {
                childBadgeRepository.save(new ChildBadge(child, sectionBadge, now));
                return EarnedBadgeResponse.from(sectionBadge);
            }
        }
        return null;
    }
}
