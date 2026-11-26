package com.knuawsteam2.backend.training;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "관리자 화면의 섹션과 그 안의 레슨 목록. 아이 진행 상태는 없다")
public record AdminSectionResponse(
        Long id,
        @Schema(example = "EARTHQUAKE") String code,
        String title,
        String disasterGroup,
        int displayOrder,
        @Schema(description = "레슨 목록. step 오름차순") List<Lesson> lessons) {

    @Schema(name = "AdminSectionLesson", description = "섹션 안의 레슨")
    public record Lesson(
            Long id,
            int step,
            String title,
            @Schema(description = "레슨 주제. 이미 쓴 주제를 피하는 데 쓴다") String topic) {

        static Lesson of(TrainingLesson lesson) {
            return new Lesson(lesson.getId(), lesson.getStep(), lesson.getTitle(), lesson.getTopic());
        }
    }

    static AdminSectionResponse of(TrainingSection section, List<TrainingLesson> lessons) {
        return new AdminSectionResponse(
                section.getId(), section.getCode(), section.getTitle(), section.getDisasterGroup(),
                section.getDisplayOrder(), lessons.stream().map(Lesson::of).toList());
    }
}
