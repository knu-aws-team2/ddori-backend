package com.knuawsteam2.backend.alert;

import java.time.Instant;
import java.util.List;

/**
 * 아이에게 보여 주는 재난 알림. 변환이 끝나지 않았으면 재난 종류별 기본 문장을 쉬운 말 자리에 넣는다.
 * remindCount 와 lastRemindedAt 은 재알림 대상 줄이 없으면 0 과 null 이다. 일련번호, 수신 지역, 변환 주체 같은 내부 값은 담지 않는다.
 */
public record ChildAlertResponse(
        Long id,
        String disasterType,
        String emergencyStep,
        Instant issuedAt,
        ConversionStatus conversionStatus,
        String easyMessage,
        List<Term> terms,
        String originalMessage,
        int remindCount,
        Instant lastRemindedAt) {

    static ChildAlertResponse from(DisasterAlert alert, AlertReminder reminder) {
        boolean done = alert.getConversionStatus() == ConversionStatus.DONE;
        return new ChildAlertResponse(
                alert.getId(),
                alert.getDisasterType(),
                alert.getEmergencyStep(),
                alert.getIssuedAt(),
                alert.getConversionStatus(),
                spokenText(alert),
                done ? alert.getTerms() : List.of(),
                alert.getMessage(),
                reminder == null ? 0 : reminder.getRemindCount(),
                reminder == null ? null : reminder.getLastRemindedAt());
    }

    /** 아이에게 보여 주고 읽어 주는 문장. 변환이 끝났으면 쉬운 말, 아니면 재난 종류별 기본 문장이다. */
    static String spokenText(DisasterAlert alert) {
        return alert.getConversionStatus() == ConversionStatus.DONE
                ? alert.getEasyMessage()
                : FallbackSentences.of(alert.getDisasterType());
    }
}
