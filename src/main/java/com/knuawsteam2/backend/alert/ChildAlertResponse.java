package com.knuawsteam2.backend.alert;

import java.time.Instant;
import java.util.List;

/**
 * 아이에게 보여 주는 재난 알림. 변환이 끝나지 않았으면 재난 종류별 기본 문장을 쉬운 말 자리에 넣는다.
 * 일련번호, 수신 지역, 변환 주체 같은 내부 값은 담지 않는다.
 */
public record ChildAlertResponse(
        Long id,
        String disasterType,
        String emergencyStep,
        Instant issuedAt,
        ConversionStatus conversionStatus,
        String easyMessage,
        List<Term> terms,
        String originalMessage) {

    static ChildAlertResponse from(DisasterAlert alert) {
        boolean done = alert.getConversionStatus() == ConversionStatus.DONE;
        return new ChildAlertResponse(
                alert.getId(),
                alert.getDisasterType(),
                alert.getEmergencyStep(),
                alert.getIssuedAt(),
                alert.getConversionStatus(),
                done ? alert.getEasyMessage() : FallbackSentences.of(alert.getDisasterType()),
                done ? alert.getTerms() : List.of(),
                alert.getMessage());
    }
}
