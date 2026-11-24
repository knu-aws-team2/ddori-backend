package com.knuawsteam2.backend.alert;

import com.knuawsteam2.backend.guardian.GuardianEventEmitters;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 재알림이 커밋된 뒤 별도 스레드에서 그 아이의 보호자 스트림으로 {@code no-response} 를 보낸다.
 * 이벤트의 guardianId 를 바로 쓰고 DB 를 읽지 않는다. 어떤 실패도 재알림 처리에 영향을 주지 않는다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AlertReminderStreamListener {

    static final String EVENT_NAME = "no-response";

    private final GuardianEventEmitters emitters;

    @Async("guardianEventExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onReminded(AlertRemindedEvent event) {
        try {
            emitters.send(event.guardianId(), EVENT_NAME, new NoResponseMessage(
                    event.alertId(), event.childId(), event.remindCount(), event.maxRemindCount(),
                    event.remindedAt(), event.last()));
        } catch (Exception e) {
            log.warn("보호자 스트림 무응답 전달 실패 alertId={} childId={} cause={}",
                    event.alertId(), event.childId(), e.getClass().getSimpleName());
        }
    }
}
