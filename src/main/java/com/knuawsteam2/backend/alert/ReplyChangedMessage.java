package com.knuawsteam2.backend.alert;

import java.time.Instant;

/**
 * 보호자 스트림의 {@code reply-changed} 이벤트 본문. 위치는 SAFE 면 null 이다.
 * {@code statusChanged} 는 {@link AlertReplySavedEvent} 의 값이다.
 */
public record ReplyChangedMessage(
        Long alertId,
        Long childId,
        ReplyStatus status,
        ReplyLocation location,
        Instant respondedAt,
        boolean statusChanged) {
}
