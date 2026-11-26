package com.knuawsteam2.backend.alert;

import com.knuawsteam2.backend.global.aws.AwsBedrockProperties;
import com.knuawsteam2.backend.global.aws.BedrockGuardrailClient;
import com.knuawsteam2.backend.global.aws.GuardrailRef;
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
    private final ObjectProvider<AwsBedrockProperties> propertiesProvider;

    @Async("easyMessageExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAlertCreated(DisasterAlertCreatedEvent event) {
        Long alertId = event.alertId();
        long startNanos = System.nanoTime();
        try {
            EasyMessage easyMessage = converter.convert(event.message());
            validator.validate(event.message().message(), easyMessage);
            boolean guardrailChecked = checkGuardrail(event.message().message(), easyMessage);
            // 검사한 형태 그대로 저장하도록 공백을 정리한 복사본을 넘긴다.
            disasterAlertService.completeConversion(alertId, easyMessage.normalized(), converter.name());
            // 운영에서 변환이 실제로 됐는지 로그로 알 수 있게 남긴다. 문장 내용은 남기지 않는다.
            log.info("쉬운 말 변환 완료 alertId={} converter={} guardrail={} elapsedMs={}",
                    alertId, converter.name(), guardrailChecked, (System.nanoTime() - startNanos) / 1_000_000);
        } catch (Exception e) {
            log.warn("쉬운 말 변환 실패 alertId={} cause={}: {}", alertId, e.getClass().getSimpleName(), e.getMessage());
            markFailed(alertId);
        }
    }

    /** Guardrail로 검사했으면 true, Guardrail이 꺼져 있어 건너뛰었으면 false. 막히면 예외. */
    private boolean checkGuardrail(String original, EasyMessage easyMessage) {
        BedrockGuardrailClient guardrail = guardrailProvider.getIfAvailable();
        AwsBedrockProperties properties = propertiesProvider.getIfAvailable();
        if (guardrail == null || properties == null) {
            return false;
        }
        GuardrailRef ref = properties.guardrails().easyMessage();
        if (!ref.configured()) {
            return false;
        }
        GuardrailResult result = guardrail.checkGrounded(ref, original, GUARDRAIL_QUERY, easyMessage.sentence());
        if (result.blocked()) {
            throw new EasyMessageConversionException("Guardrail이 막았다. reasons=" + result.reasons());
        }
        return true;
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
