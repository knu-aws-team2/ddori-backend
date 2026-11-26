package com.knuawsteam2.backend.alert;

import java.time.Instant;
import java.util.List;

/** 보호자 화면의 알림 한 건과, 그 알림 지역에 맞는 내 아이들의 응답. */
public record GuardianAlertResponse(
        Long id,
        String disasterType,
        String emergencyStep,
        Instant issuedAt,
        String originalMessage,
        List<ChildReply> children) {

    /**
     * reply 는 아이가 아직 응답하지 않았으면 null 이다. 응답이 없을 때 noResponseSince 가 있으면 응답 없음, 없으면 응답 전이다.
     * noResponseSince 는 첫 재알림 시각, lastRemindedAt 은 마지막 재알림 시각이다. 한 번만 재알림했으면 둘이 같다.
     * remindCount, noResponseSince, lastRemindedAt 은 재알림 대상 줄이 없거나 재알림 전이면 0, null, null 이다.
     */
    public record ChildReply(
            Long childId,
            String childName,
            AlertReplyResponse reply,
            int remindCount,
            Instant noResponseSince,
            Instant lastRemindedAt) {
    }
}
