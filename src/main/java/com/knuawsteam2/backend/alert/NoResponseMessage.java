package com.knuawsteam2.backend.alert;

import java.time.Instant;

/** 보호자 스트림의 {@code no-response} 이벤트 본문. 위치와 아이 이름은 담지 않는다. */
public record NoResponseMessage(
        Long alertId,
        Long childId,
        int remindCount,
        int maxRemindCount,
        Instant remindedAt,
        boolean last) {
}
