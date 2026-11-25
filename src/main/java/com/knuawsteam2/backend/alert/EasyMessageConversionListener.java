package com.knuawsteam2.backend.alert;

import com.knuawsteam2.backend.global.aws.BedrockGuardrailClient;
import com.knuawsteam2.backend.global.aws.GuardrailResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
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

    private static final String GUARDRAIL_QUERY = "이 재난문자를 초등학교 저학년이 이해할 수 있는 쉬운 말로 바꿔 줘.";

    private final EasyMessageConverter converter;
    private final EasyMessageValidator validator;
    private final DisasterAlertService disasterAlertService;
    private final ObjectProvider<BedrockGuardrailClient> guardrailProvider;

    @Async("easyMessageExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAlertCreated(DisasterAlertCreatedEvent event) {
        Long alertId = event.alertId();
        try {
            EasyMessage easyMessage = converter.convert(event.message());
            validator.validate(event.message().message(), easyMessage);
            checkGuardrail(event.message().message(), easyMessage);
            // 검사한 형태 그대로 저장하도록 공백을 정리한 복사본을 넘긴다.
            disasterAlertService.completeConversion(alertId, easyMessage.normalized(), converter.name());
        } catch (Exception e) {
            log.warn("쉬운 말 변환 실패 alertId={} cause={}: {}", alertId, e.getClass().getSimpleName(), e.getMessage());
            markFailed(alertId);
        }
    }

    private void checkGuardrail(String original, EasyMessage easyMessage) {
        BedrockGuardrailClient guardrail = guardrailProvider.getIfAvailable();
        if (guardrail == null) {
            return;
        }
        GuardrailResult result = guardrail.checkGrounded(original, GUARDRAIL_QUERY, easyMessage.sentence());
        if (result.blocked()) {
            throw new EasyMessageConversionException("Guardrail이 막았다. reasons=" + result.reasons());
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
