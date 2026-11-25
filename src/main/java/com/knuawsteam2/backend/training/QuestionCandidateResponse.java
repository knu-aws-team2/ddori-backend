package com.knuawsteam2.backend.training;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "만든 문제 후보. 저장하지 않는다")
public record QuestionCandidateResponse(
        Long lessonId,
        String topic,
        @Schema(description = "요청한 문제 수 합계") int requestedCount,
        @Schema(description = "생성기가 만든 문제 수. 검증 전") int generatedCount,
        @Schema(description = "검증에서 빠진 문제 수") int rejectedCount,
        @Schema(description = "검증을 통과한 문제 후보") List<QuestionCandidate> candidates,
        @Schema(description = "빠진 문제의 유형과 이유") List<Rejection> rejections) {

    public record Rejection(QuestionType type, RejectionReason reason) {}
}
