package com.knuawsteam2.backend.training;

public record TrainingLessonSummaryResponse(
        Long id,
        int step,
        String title,
        LessonStatus status,
        boolean isNew) {

    public static TrainingLessonSummaryResponse of(TrainingLesson lesson, LessonStatus status, boolean isNew) {
        return new TrainingLessonSummaryResponse(lesson.getId(), lesson.getStep(), lesson.getTitle(), status, isNew);
    }
}
