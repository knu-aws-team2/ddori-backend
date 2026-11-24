package com.knuawsteam2.backend.alert;

import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 새 재난 알림이 커밋된 뒤 별도 스레드에서 회차별 재알림 일정을 만든다.
 * 일정 만들기가 실패해도 알림과 대상은 이미 저장되어 있다. 회차마다 따로 잡아 한 회차의 실패가 다음 회차를 막지 않게 한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReminderScheduleListener {

    private static final Duration MIN_LEAD = Duration.ofMinutes(1);

    private final AlertReminderRepository alertReminderRepository;
    private final DisasterAlertRepository disasterAlertRepository;
    private final ReminderProperties properties;
    private final ReminderTimer timer;

    @Async("reminderExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAlertCreated(DisasterAlertCreatedEvent event) {
        Long alertId = event.alertId();
        Instant createdAt;
        try {
            if (!alertReminderRepository.existsByAlertId(alertId)) {
                return;
            }
            createdAt = disasterAlertRepository.findById(alertId).map(DisasterAlert::getCreatedAt).orElse(null);
        } catch (Exception e) {
            log.warn("재알림 일정을 만들 알림을 읽지 못했다 alertId={} cause={}: {}",
                    alertId, e.getClass().getSimpleName(), e.getMessage());
            return;
        }
        if (createdAt == null) {
            return;
        }
        for (int round = 1; round <= properties.maxCount(); round++) {
            try {
                Instant earliest = Instant.now().plus(MIN_LEAD);
                Instant planned = properties.fireAt(createdAt, round);
                timer.schedule(alertId, round, planned.isBefore(earliest) ? earliest : planned);
            } catch (Exception e) {
                log.warn("재알림 일정 만들기 실패 alertId={} round={} cause={}: {}",
                        alertId, round, e.getClass().getSimpleName(), e.getMessage());
            }
        }
    }
}
