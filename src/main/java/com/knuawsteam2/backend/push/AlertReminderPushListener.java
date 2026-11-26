package com.knuawsteam2.backend.push;

import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.alert.AlertRemindedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 재알림 회차가 커밋된 뒤 별도 스레드에서 그 아이와 보호자에게 Web Push를 보낸다.
 * 어떤 실패도 재알림 처리와 SSE 전달에 영향을 주지 않는다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AlertReminderPushListener {

    private final ChildRepository childRepository;
    private final PushDeliveryService pushDeliveryService;

    @Async("pushExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onReminded(AlertRemindedEvent event) {
        try {
            pushDeliveryService.sendToChild(
                    event.childId(),
                    PushMessageFactory.noResponseForChild(event.alertId()),
                    PushUrgency.HIGH);
        } catch (Exception e) {
            log.warn("아이 재알림 Web Push 발송 실패 alertId={} childId={} cause={}: {}",
                    event.alertId(), event.childId(), e.getClass().getSimpleName(), e.getMessage());
        }

        try {
            String childName = childRepository.findById(event.childId())
                    .map(Child::getName)
                    .orElse("아이");
            pushDeliveryService.sendToGuardian(
                    event.guardianId(),
                    PushMessageFactory.noResponseForGuardian(event.alertId(), childName),
                    PushUrgency.HIGH);
        } catch (Exception e) {
            log.warn("보호자 재알림 Web Push 발송 실패 alertId={} childId={} guardianId={} cause={}: {}",
                    event.alertId(), event.childId(), event.guardianId(),
                    e.getClass().getSimpleName(), e.getMessage());
        }
    }
}
