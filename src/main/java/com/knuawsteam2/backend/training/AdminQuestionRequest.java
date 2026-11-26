package com.knuawsteam2.backend.training;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * 관리자가 수락하거나 고친 문제 한 개. 후보 응답(QuestionCandidate)과 같은 이름을 쓴다.
 * 형식과 출처는 요청 검증(@Valid)이 아니라 서비스가 후보 생성 때와 같은 규칙으로 검사한다.
 */
@Schema(description = "저장할 문제. 후보 응답의 값을 그대로 보내거나 고쳐서 보낸다")
public record AdminQuestionRequest(
        QuestionType type,
        String question,
        @Schema(description = "보기. 순서 맞추기는 저장할 때 answer 순서로 바꿔 저장한다") List<String> options,
        @Schema(description = "정답. 순서 맞추기는 올바른 순서") List<String> answer,
        String explanation,
        @Schema(description = "근거 원문 파일 이름", example = "earthquake.md") String sourceId,
        @Schema(description = "근거 원문 문장. 순서 맞추기는 1~3줄을 줄바꿈으로 이은 값") String sourceQuote) {}
