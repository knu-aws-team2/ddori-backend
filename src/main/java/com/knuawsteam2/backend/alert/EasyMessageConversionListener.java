package com.knuawsteam2.backend.alert;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 새 재난 알림이 커밋된 뒤 별도 스레드에서 쉬운 말로 바꾼다.
 * 트랜잭션은 걸지 않는다. 저장은 {@link DisasterAlertService} 메서드가 각자 트랜잭션으로 한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EasyMessageConversionListener {

    private final EasyMessageConverter converter;
    private final EasyMessageValidator validator;
    private final DisasterAlertService disasterAlertService;

    @Async("easyMessageExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAlertCreated(DisasterAlertCreatedEvent event) {
        Long alertId = event.alertId();
        try {
            EasyMessage easyMessage = converter.convert(event.message());
            validator.validate(event.message().message(), easyMessage);
            // 검사한 형태 그대로 저장하도록 공백을 정리한 복사본을 넘긴다.
            disasterAlertService.completeConversion(alertId, easyMessage.normalized(), converter.name());
        } catch (Exception e) {
            log.warn("쉬운 말 변환 실패 alertId={} cause={}: {}", alertId, e.getClass().getSimpleName(), e.getMessage());
            markFailed(alertId);
        }
    }

    private void markFailed(Long alertId) {
        try {
            disasterAlertService.failConversion(alertId);
        } catch (Exception e) {
            log.error("변환 실패 상태 기록에 실패했습니다 alertId={} cause={}: {}",
                    alertId, e.getClass().getSimpleName(), e.getMessage());
        }
    }
}
