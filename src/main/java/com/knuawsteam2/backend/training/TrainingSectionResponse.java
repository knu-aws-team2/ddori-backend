package com.knuawsteam2.backend.training;

import java.util.List;

public record TrainingSectionResponse(
        Long id,
        String code,
        String title,
        String disasterGroup,
        int displayOrder,
        int completedLessonCount,
        int totalLessonCount,
        List<TrainingLessonSummaryResponse> lessons) {
}
