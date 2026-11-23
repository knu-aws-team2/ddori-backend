package com.knuawsteam2.backend.alert;

/**
 * 응답이 처음 저장됐거나 값이 바뀌었을 때 한 번 발행한다. 위치는 담지 않는다.
 * <p>트랜잭션 안에서 발행하므로 리스너는 {@code @TransactionalEventListener(AFTER_COMMIT)} 로 받는다.
 * <p>{@code status} 는 발행 시점 값이다. 빠르게 두 번 바뀌면 순서가 뒤바뀔 수 있으니,
 * 지금 상태가 필요하면 DB 의 현재 행을 읽는다.
 */
public record AlertReplySavedEvent(Long alertId, Long childId, ReplyStatus status) {
}
