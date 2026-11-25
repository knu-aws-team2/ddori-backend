package com.knuawsteam2.backend.training;

import java.util.List;

public record TrainingLessonDetailResponse(
        Long id,
        Long sectionId,
        String sectionCode,
        int step,
        String title,
        LessonStatus status,
        List<TrainingQuestionResponse> questions) {
}
