package com.knuawsteam2.backend.training;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "만든 문제 후보. 저장하지 않는다")
public record QuestionCandidateResponse(
        @Schema(description = "요청한 주제") String topic,
        @Schema(description = "요청한 문제 수 합계") int requestedCount,
        @Schema(description = "생성기가 만든 문제 수. 검증 전. 요청 수를 넘었거나 요청하지 않은 유형의 문제는 "
                + "candidates와 rejections 어디에도 넣지 않고 버려서, candidates 수와 rejectedCount의 합보다 클 수 있다") int generatedCount,
        @Schema(description = "검증에서 빠진 문제 수") int rejectedCount,
        @Schema(description = "검증을 통과한 문제 후보") List<QuestionCandidate> candidates,
        @Schema(description = "빠진 문제의 유형과 이유") List<Rejection> rejections) {

    public record Rejection(
            @Schema(description = "문제 유형. 모델이 유형 없이 문제를 돌려주면 null", nullable = true) QuestionType type,
            RejectionReason reason) {}
}
