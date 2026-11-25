package com.knuawsteam2.backend.training;

import java.time.Instant;

/**
 * 아이 배지 목록 조회 응답 한 건.
 * 전체 배지를 획득 여부(earned), 획득 시각(earnedAt), 현재 진행도(currentLessonCount / requiredLessonCount)와 함께 내려준다.
 */
public record ChildBadgeResponse(
        Long id,
        String code,
        String name,
        Long sectionId,
        String sectionCode,
        int requiredLessonCount,
        int currentLessonCount,
        boolean earned,
        Instant earnedAt) {
}
