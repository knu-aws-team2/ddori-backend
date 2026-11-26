package com.knuawsteam2.backend.alert;

import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 재난문자를 받아 재난 알림을 만드는 곳.
 * 모의 재난문자 API와 SQS 수신(#13)이 모두 이 서비스를 부른다.
 * 새 알림은 커밋 후 쉬운 말 변환을 시작한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DisasterAlertService {

    private final DisasterAlertRepository disasterAlertRepository;
    private final AlertReminderService alertReminderService;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 같은 일련번호로 이미 만든 알림이 있으면 새로 만들지 않고 그 알림을 돌려준다.
     * 수집 Lambda는 1분마다 최근 목록을 보내서 같은 문자가 여러 번 들어오고, SQS도 같은 메시지를 두 번 줄 수 있다.
     * 동시에 같은 문자가 들어오는 경우는 DB의 UNIQUE 제약이 막는다.
     */
    @Transactional
    public ReceiveResult receive(DisasterMessage message) {
        return disasterAlertRepository.findBySerialNumber(message.serialNumber())
                .map(existing -> new ReceiveResult(existing, false))
                .orElseGet(() -> {
                    DisasterAlert saved = disasterAlertRepository.save(new DisasterAlert(message));
                    alertReminderService.createTargets(saved);
                    eventPublisher.publishEvent(new DisasterAlertCreatedEvent(saved.getId(), message));
                    return new ReceiveResult(saved, true);
                });
    }

    @Transactional
    public void completeConversion(Long alertId, EasyMessage easyMessage, String convertedBy) {
        disasterAlertRepository.findById(alertId).ifPresentOrElse(
                alert -> alert.completeConversion(easyMessage, convertedBy),
                () -> log.warn("변환 결과를 저장할 알림이 없다. alertId={}", alertId));
    }

    @Transactional
    public void failConversion(Long alertId) {
        disasterAlertRepository.findById(alertId).ifPresentOrElse(
                DisasterAlert::failConversion,
                () -> log.warn("변환 실패를 기록할 알림이 없다. alertId={}", alertId));
    }

    @Transactional(readOnly = true)
    public List<DisasterAlert> listRecentMockAlerts() {
        return disasterAlertRepository.findTop20BySerialNumberStartingWithOrderByIssuedAtDescIdDesc("MOCK-");
    }

    /**
     * @param created 이번에 새로 만들었으면 true, 이미 있던 알림이면 false
     */
    public record ReceiveResult(DisasterAlert alert, boolean created) {
    }
}
