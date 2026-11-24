package com.knuawsteam2.backend.alert;

import java.time.Instant;

/** 응답 없는 아이를 한 회차 재알림으로 처리했을 때 발행한다. */
public record AlertRemindedEvent(
        Long alertId,
        Long childId,
        Long guardianId,
        int remindCount,
        int maxRemindCount,
        Instant remindedAt,
        boolean last) {
}
