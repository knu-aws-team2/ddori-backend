package com.knuawsteam2.backend.alert;

import com.knuawsteam2.backend.guardian.GuardianEventEmitters;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 아이 응답이 커밋된 뒤 별도 스레드에서 그 아이의 보호자 스트림으로 {@code reply-changed} 를 보낸다.
 * 이벤트의 status 는 발행 시점 값이라 쓰지 않고 DB 의 현재 행을 읽는다.
 * 어떤 실패도 아이의 응답 저장에 영향을 주지 않는다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AlertReplyStreamListener {

    static final String EVENT_NAME = "reply-changed";

    private final AlertReplyRepository alertReplyRepository;
    private final GuardianEventEmitters emitters;

    @Async("guardianEventExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onReplySaved(AlertReplySavedEvent event) {
        try {
            // 보호자 id 까지 한 번에 읽어, 트랜잭션 밖에서 LAZY 초기화가 필요 없게 한다.
            alertReplyRepository.findWithGuardianByChildIdAndAlertId(event.childId(), event.alertId())
                    .ifPresent(reply -> emitters.send(
                            reply.getChild().getGuardian().getId(),
                            EVENT_NAME,
                            new ReplyChangedMessage(
                                    event.alertId(), event.childId(), reply.getStatus(), reply.getLocation(),
                                    reply.getRespondedAt(), event.statusChanged())));
        } catch (Exception e) {
            log.warn("보호자 스트림 전달 실패 alertId={} childId={} cause={}: {}",
                    event.alertId(), event.childId(), e.getClass().getSimpleName(), e.getMessage());
        }
    }
}
