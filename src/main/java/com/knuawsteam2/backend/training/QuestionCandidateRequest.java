package com.knuawsteam2.backend.training;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@Schema(description = "만들 문제 수. 유형마다 0개에서 4개, 모두 합쳐 1개에서 6개")
public record QuestionCandidateRequest(
        @Schema(description = "OX 문제 수", example = "2") @Min(0) @Max(4) int oxCount,
        @Schema(description = "객관식 문제 수", example = "2") @Min(0) @Max(4) int multipleChoiceCount,
        @Schema(description = "순서 맞추기 문제 수", example = "0") @Min(0) @Max(4) int orderingCount) {

    QuestionCounts toCounts() {
        return new QuestionCounts(oxCount, multipleChoiceCount, orderingCount);
    }
}
