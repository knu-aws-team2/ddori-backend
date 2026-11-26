package com.knuawsteam2.backend.alert;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/**
 * 관리자가 최근 보낸 모의 재난문자 한 건.
 * 쉬운 말 변환이 끝나지 않았으면 재난 종류별 기본 문장과 빈 단어 풀이를 돌려준다.
 */
public record MockDisasterMessageItemResponse(
        @Schema(description = "재난 알림 id", example = "1")
        Long alertId,

        @Schema(description = "일련번호", example = "MOCK-demo-1")
        String serialNumber,

        @Schema(description = "수신 지역명", example = "대구광역시 북구")
        String regionName,

        @Schema(description = "긴급단계명", example = "긴급재난")
        String emergencyStep,

        @Schema(description = "재해구분명", example = "지진")
        String disasterType,

        @Schema(description = "원래 재난문자 내용")
        String originalMessage,

        @Schema(description = "발송 시각")
        Instant issuedAt,

        @Schema(description = "쉬운 말 변환 상태")
        ConversionStatus conversionStatus,

        @Schema(description = "아이 눈높이 쉬운 말. 변환 전이나 실패면 재난 종류별 기본 문장")
        String easyMessage,

        @Schema(description = "어려운 단어 풀이. 변환 완료가 아니면 빈 배열")
        List<Term> terms) {

    static MockDisasterMessageItemResponse from(DisasterAlert alert) {
        boolean done = alert.getConversionStatus() == ConversionStatus.DONE;
        return new MockDisasterMessageItemResponse(
                alert.getId(),
                alert.getSerialNumber(),
                alert.getRegionName(),
                alert.getEmergencyStep(),
                alert.getDisasterType(),
                alert.getMessage(),
                alert.getIssuedAt(),
                alert.getConversionStatus(),
                done ? alert.getEasyMessage() : FallbackSentences.of(alert.getDisasterType()),
                done && alert.getTerms() != null ? alert.getTerms() : List.of());
    }
}
