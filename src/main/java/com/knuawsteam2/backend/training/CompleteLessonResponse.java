package com.knuawsteam2.backend.training;

public record CompleteLessonResponse(
        Long lessonId,
        boolean alreadyCompleted,
        int pointsEarned,
        int totalPoints,
        int level,
        String levelTitle,
        boolean leveledUp,
        Long nextLessonId,
        EarnedBadgeResponse newBadge) {
}
