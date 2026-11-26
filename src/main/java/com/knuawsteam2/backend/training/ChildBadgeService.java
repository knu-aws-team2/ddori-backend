package com.knuawsteam2.backend.training;

import com.knuawsteam2.backend.account.ChildNotFoundException;
import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.account.GuardianRepository;
import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 아이별 전체 배지 목록과 획득 상태·진행도를 조회한다.
 * 배지 마스터, 아이의 배지 획득 기록, 완료 레슨의 섹션 id를 각각 1회씩만 조회해 N+1 쿼리를 막는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChildBadgeService {

    private final GuardianRepository guardianRepository;
    private final ChildRepository childRepository;
    private final BadgeRepository badgeRepository;
    private final ChildBadgeRepository childBadgeRepository;
    private final TrainingLessonCompletionRepository trainingLessonCompletionRepository;

    public List<ChildBadgeResponse> getBadges(Long childId) {
        if (!childRepository.existsById(childId)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return loadBadges(childId);
    }

    /**
     * 보호자가 내 아이의 배지 목록을 조회한다.
     * 토큰의 보호자가 없으면 401(UNAUTHORIZED), 내 아이가 아니거나 없는 아이면 404(CHILD_NOT_FOUND)다.
     */
    public List<ChildBadgeResponse> getBadgesForGuardian(Long guardianId, Long childId) {
        if (!childRepository.existsByIdAndGuardianId(childId, guardianId)) {
            if (!guardianRepository.existsById(guardianId)) {
                throw new BusinessException(ErrorCode.UNAUTHORIZED);
            }
            throw new ChildNotFoundException();
        }
        return loadBadges(childId);
    }

    private List<ChildBadgeResponse> loadBadges(Long childId) {
        List<Badge> badges = badgeRepository.findAllWithSectionOrderByIdAsc();
        Map<Long, Instant> earnedAtByBadgeId = childBadgeRepository.findAllWithBadgeByChildId(childId).stream()
                .collect(Collectors.toMap(cb -> cb.getBadge().getId(), ChildBadge::getEarnedAt));

        List<Long> completedSectionIds = trainingLessonCompletionRepository.findCompletedSectionIdsByChildId(childId);
        int totalCompletedCount = completedSectionIds.size();
        Map<Long, Long> completedCountBySectionId = completedSectionIds.stream()
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));

        return badges.stream()
                .map(badge -> toResponse(badge, earnedAtByBadgeId, totalCompletedCount, completedCountBySectionId))
                .toList();
    }

    private ChildBadgeResponse toResponse(
            Badge badge,
            Map<Long, Instant> earnedAtByBadgeId,
            int totalCompletedCount,
            Map<Long, Long> completedCountBySectionId) {
        TrainingSection section = badge.getSection();
        Long sectionId = section != null ? section.getId() : null;
        String sectionCode = section != null ? section.getCode() : null;

        Instant earnedAt = earnedAtByBadgeId.get(badge.getId());
        boolean earned = earnedAt != null;

        int rawCount = section == null
                ? totalCompletedCount
                : completedCountBySectionId.getOrDefault(section.getId(), 0L).intValue();
        int currentLessonCount = earned
                ? badge.getRequiredLessonCount()
                : Math.min(rawCount, badge.getRequiredLessonCount());

        return new ChildBadgeResponse(
                badge.getId(),
                badge.getCode(),
                badge.getName(),
                sectionId,
                sectionCode,
                badge.getRequiredLessonCount(),
                currentLessonCount,
                earned,
                earnedAt);
    }
}
