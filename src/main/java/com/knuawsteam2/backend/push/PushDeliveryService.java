package com.knuawsteam2.backend.push;

import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

/**
 * 아이 또는 보호자의 모든 등록 기기로 Web Push를 발송하고, 404/410으로 만료된 구독을 지운다.
 * 어떤 실패도 호출자(알림 저장, 응답 저장, 재알림)에 예외를 전파하지 않는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PushDeliveryService {

    private final PushSubscriptionRepository pushSubscriptionRepository;
    private final PushSubscriptionService pushSubscriptionService;
    private final WebPushClient webPushClient;
    private final JsonMapper jsonMapper;

    public void sendToChild(Long childId, PushPayload payload, PushUrgency urgency) {
        if (!webPushClient.isEnabled()) {
            return;
        }
        List<PushSubscription> subscriptions = pushSubscriptionRepository.findAllByChildIdOrderByIdAsc(childId);
        sendToSubscriptions(subscriptions, payload, urgency);
    }

    public void sendToGuardian(Long guardianId, PushPayload payload, PushUrgency urgency) {
        if (!webPushClient.isEnabled()) {
            return;
        }
        List<PushSubscription> subscriptions = pushSubscriptionRepository.findAllByGuardianIdOrderByIdAsc(guardianId);
        sendToSubscriptions(subscriptions, payload, urgency);
    }

    void sendToSubscriptions(List<PushSubscription> subscriptions, PushPayload payload, PushUrgency urgency) {
        if (!webPushClient.isEnabled() || subscriptions.isEmpty()) {
            return;
        }
        String payloadJson;
        try {
            payloadJson = jsonMapper.writeValueAsString(payload);
        } catch (Exception e) {
            log.warn("Web Push 본문 직렬화 실패 type={} alertId={} cause={}",
                    payload.type(), payload.alertId(), e.getClass().getSimpleName());
            return;
        }
        for (PushSubscription subscription : subscriptions) {
            deliverOne(subscription, payloadJson, urgency);
        }
    }

    private void deliverOne(PushSubscription subscription, String payloadJson, PushUrgency urgency) {
        PushSendResult result;
        try {
            result = webPushClient.send(subscription, payloadJson, urgency);
        } catch (Exception e) {
            log.warn("Web Push 발송 호출 실패 subscriptionId={} cause={}: {}",
                    subscription.getId(), e.getClass().getSimpleName(), e.getMessage());
            return;
        }
        if (result == PushSendResult.GONE) {
            try {
                pushSubscriptionService.deleteExpired(subscription);
                log.info("만료된 Web Push 구독을 삭제했습니다. subscriptionId={}", subscription.getId());
            } catch (Exception e) {
                log.warn("만료된 Web Push 구독 삭제 실패 subscriptionId={} cause={}: {}",
                        subscription.getId(), e.getClass().getSimpleName(), e.getMessage());
            }
        }
    }
}
