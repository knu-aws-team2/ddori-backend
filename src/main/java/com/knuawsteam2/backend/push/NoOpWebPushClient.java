package com.knuawsteam2.backend.push;

/** VAPID 키가 없을 때 쓰는 빈 구현체. 앱은 정상 기동하고 푸시 발송만 건너뛴다. */
public class NoOpWebPushClient implements WebPushClient {

    @Override
    public boolean isEnabled() {
        return false;
    }

    @Override
    public PushSendResult send(PushSubscription subscription, String payloadJson, PushUrgency urgency) {
        return PushSendResult.SUCCESS;
    }
}
