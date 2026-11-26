package com.knuawsteam2.backend.push;

/** Web Push RFC 8030 Urgency 헤더 값. 재난 알림과 재알림, 도와줘요 응답은 HIGH로 보낸다. */
public enum PushUrgency {
    NORMAL,
    HIGH
}
