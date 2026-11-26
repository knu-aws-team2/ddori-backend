package com.knuawsteam2.backend.alert;

import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.guardian.GuardianEventEmitters;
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
 * 새 재난 알림이 커밋된 뒤 별도 스레드에서 대상 아이의 보호자 스트림으로 {@code alert-received} 를 보낸다.
 * 대상은 알림을 만들 때 생긴 재알림 대상({@code alert_reminder})이고, 보호자마다 한 번 보낸다.
 * {@link DisasterAlertCreatedEvent} 는 새 알림을 만들 때만 발행되므로 같은 일련번호가 다시 들어와도 다시 보내지 않는다.
 * 어떤 실패도 쉬운 말 변환과 재알림 예약에 영향을 주지 않는다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AlertReceivedStreamListener {

    static final String EVENT_NAME = "alert-received";

    private final AlertReminderRepository alertReminderRepository;
    private final GuardianEventEmitters emitters;

    @Async("guardianEventExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAlertCreated(DisasterAlertCreatedEvent event) {
        Long alertId = event.alertId();
        Map<Long, List<Long>> childIdsByGuardian;
        try {
            // 아이와 보호자까지 한 번에 읽어, 트랜잭션 밖에서 LAZY 초기화가 필요 없게 한다.
            childIdsByGuardian = alertReminderRepository.findAllWithGuardianByAlertId(alertId).stream()
                    .map(AlertReminder::getChild)
                    .collect(Collectors.groupingBy(
                            child -> child.getGuardian().getId(),
                            TreeMap::new,
                            Collectors.mapping(Child::getId, Collectors.toList())));
        } catch (Exception e) {
            log.warn("보호자 스트림에 보낼 알림 대상을 읽지 못했다 alertId={} cause={}: {}",
                    alertId, e.getClass().getSimpleName(), e.getMessage());
            return;
        }
        DisasterMessage message = event.message();
        childIdsByGuardian.forEach((guardianId, childIds) -> {
            try {
                emitters.send(guardianId, EVENT_NAME, new AlertReceivedMessage(
                        alertId, message.disasterType(), message.issuedAt(), childIds.stream().sorted().toList()));
            } catch (Exception e) {
                log.warn("보호자 스트림 알림 전달 실패 alertId={} guardianId={} cause={}: {}",
                        alertId, guardianId, e.getClass().getSimpleName(), e.getMessage());
            }
        });
    }
}
