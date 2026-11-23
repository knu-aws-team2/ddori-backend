package com.knuawsteam2.backend.alert;

/**
 * 응답이 처음 저장됐거나 값이 바뀌었을 때 한 번 발행한다. 위치는 담지 않는다.
 * <p>트랜잭션 안에서 발행하므로 리스너는 {@code @TransactionalEventListener(AFTER_COMMIT)} 로 받는다.
 * <p>{@code status} 는 발행 시점 값이다. 빠르게 두 번 바뀌면 순서가 뒤바뀔 수 있으니,
 * 지금 상태가 필요하면 DB 의 현재 행을 읽는다.
 * <p>{@code statusChanged} 는 처음 응답했거나 SAFE 와 HELP 사이를 바꿨을 때 true 다.
 * HELP 를 다시 누를 때마다 좌표가 조금씩 달라지므로, 위치만 바뀐 경우는 false 다.
 * 보호자 푸시는 true 일 때만 보내고, false 는 보호자 화면의 위치 갱신에만 쓴다.
 */
public record AlertReplySavedEvent(Long alertId, Long childId, ReplyStatus status, boolean statusChanged) {
}
