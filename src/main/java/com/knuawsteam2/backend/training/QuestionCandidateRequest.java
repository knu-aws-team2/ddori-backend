package com.knuawsteam2.backend.training;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "문제를 만들 주제와 만들 문제 수. 유형마다 0개에서 ai.quiz.max-per-type(기본 4)개, 모두 합쳐 1개에서 "
        + "ai.quiz.max-total-questions(기본 6)개. 상한은 서비스가 설정값으로 검사한다.")
public record QuestionCandidateRequest(
        @Schema(description = "레슨 주제. 행동요령 근거를 찾는 검색어로 쓴다. 레슨을 저장할 때도 같은 주제를 보낸다",
                example = "엘리베이터에 있을 때")
        @NotBlank @Size(max = 200) String topic,
        @Schema(description = "OX 문제 수", example = "2") @Min(0) int oxCount,
        @Schema(description = "객관식 문제 수", example = "2") @Min(0) int multipleChoiceCount,
        @Schema(description = "순서 맞추기 문제 수", example = "0") @Min(0) int orderingCount) {

    QuestionCounts toCounts() {
        return new QuestionCounts(oxCount, multipleChoiceCount, orderingCount);
    }
}
