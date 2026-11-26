package com.knuawsteam2.backend.training;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

@Schema(description = "검수를 끝낸 레슨과 문제 4개. 레슨과 문제를 한 번에 저장한다")
public record AdminLessonCreateRequest(
        @Schema(description = "레슨을 넣을 섹션 id", example = "1") @NotNull Long sectionId,
        @Schema(description = "레슨 제목. 아이 학습 경로에 그대로 보이므로 중간점과 줄표를 쓸 수 없다", example = "엘리베이터에 있을 때")
        @NotBlank @Size(max = 100)
        @Pattern(regexp = QuestionCandidateValidator.NO_FORBIDDEN_CHARACTERS_PATTERN,
                message = "제목에는 중간점이나 줄표를 쓸 수 없어요.")
        String title,
        @Schema(description = "레슨 주제. 후보를 만들 때 쓴 주제", example = "엘리베이터에 있을 때")
        @NotBlank @Size(max = 200) String topic,
        @Schema(description = "문제 4개. 이 순서가 레슨 안 문제 순서다")
        @NotNull @Size(min = 4, max = 4) List<@NotNull AdminQuestionRequest> questions) {}
