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
     * remindCount 와 noResponseSince 는 재알림 대상 줄이 없으면 0 과 null 이다.
     */
    public record ChildReply(
            Long childId, String childName, AlertReplyResponse reply, int remindCount, Instant noResponseSince) {
    }
}
