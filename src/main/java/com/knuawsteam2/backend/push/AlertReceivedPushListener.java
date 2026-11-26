package com.knuawsteam2.backend.push;

import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.alert.AlertReminder;
import com.knuawsteam2.backend.alert.AlertReminderRepository;
import com.knuawsteam2.backend.alert.DisasterAlertCreatedEvent;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 새 재난 알림이 커밋된 뒤 별도 스레드에서 대상 아이와 그 보호자(보호자마다 한 번)에게 Web Push를 보낸다.
 * 대상은 알림을 만들 때 생긴 {@code alert_reminder} 줄의 아이들과 그 보호자다.
 * 어떤 실패도 알림 저장, 쉬운 말 변환, SSE, 재알림 예약에 영향을 주지 않는다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AlertReceivedPushListener {

    private final AlertReminderRepository alertReminderRepository;
    private final PushDeliveryService pushDeliveryService;

    @Async("pushExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAlertCreated(DisasterAlertCreatedEvent event) {
        Long alertId = event.alertId();
        List<Child> targetChildren;
        try {
            targetChildren = alertReminderRepository.findAllWithGuardianByAlertId(alertId).stream()
                    .map(AlertReminder::getChild)
                    .sorted(Comparator.comparing(Child::getId))
                    .toList();
        } catch (Exception e) {
            log.warn("Web Push 알림 대상을 읽지 못했다 alertId={} cause={}: {}",
                    alertId, e.getClass().getSimpleName(), e.getMessage());
            return;
        }
        if (targetChildren.isEmpty()) {
            return;
        }

        PushPayload childPayload = PushMessageFactory.alertReceivedForChild(alertId);
        for (Child child : targetChildren) {
            try {
                pushDeliveryService.sendToChild(child.getId(), childPayload, PushUrgency.HIGH);
            } catch (Exception e) {
                log.warn("아이 Web Push 발송 실패 alertId={} childId={} cause={}: {}",
                        alertId, child.getId(), e.getClass().getSimpleName(), e.getMessage());
            }
        }

        Map<Long, List<String>> childNamesByGuardian = targetChildren.stream()
                .collect(Collectors.groupingBy(
                        child -> child.getGuardian().getId(),
                        TreeMap::new,
                        Collectors.mapping(Child::getName, Collectors.toList())));
        childNamesByGuardian.forEach((guardianId, childNames) -> {
            try {
                PushPayload guardianPayload = PushMessageFactory.alertReceivedForGuardian(alertId, childNames);
                pushDeliveryService.sendToGuardian(guardianId, guardianPayload, PushUrgency.HIGH);
            } catch (Exception e) {
                log.warn("보호자 Web Push 발송 실패 alertId={} guardianId={} cause={}: {}",
                        alertId, guardianId, e.getClass().getSimpleName(), e.getMessage());
            }
        });
    }
}
