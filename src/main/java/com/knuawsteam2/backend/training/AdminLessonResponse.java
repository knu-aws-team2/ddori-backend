package com.knuawsteam2.backend.training;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "저장한 레슨")
public record AdminLessonResponse(
        Long id,
        Long sectionId,
        @Schema(description = "섹션 안 단계 번호. 서버가 마지막 단계 + 1로 정한다") int step,
        String title,
        String topic,
        int questionCount) {

    static AdminLessonResponse of(TrainingLesson lesson, int questionCount) {
        return new AdminLessonResponse(
                lesson.getId(), lesson.getSection().getId(), lesson.getStep(),
                lesson.getTitle(), lesson.getTopic(), questionCount);
    }
}
