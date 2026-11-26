package com.knuawsteam2.backend.training;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "관리자 레슨 추천 주제. 행동요령 원문의 소제목에서 뽑아 AI 호출 없이 돌려준다")
public record AdminTopicSuggestionResponse(
        @Schema(description = "추천 주제. 문제 후보 생성의 topic으로 바로 쓸 수 있다", example = "지진 - 엘리베이터에 있을 경우")
        String topic,
        @Schema(description = "근거가 되는 행동요령 원문 파일 이름", example = "earthquake.md")
        String sourceId,
        @Schema(description = "이 섹션에 이미 같은 주제의 레슨이 있는지 여부", example = "false")
        boolean used) {}
