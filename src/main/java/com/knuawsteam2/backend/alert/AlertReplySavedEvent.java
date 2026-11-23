package com.knuawsteam2.backend.alert;

/** 응답이 처음 저장됐거나 값이 바뀌었을 때 한 번 발행한다. 위치는 담지 않는다. */
public record AlertReplySavedEvent(Long alertId, Long childId, ReplyStatus status) {
}
