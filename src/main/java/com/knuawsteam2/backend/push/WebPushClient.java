package com.knuawsteam2.backend.push;

/** 푸시 서버(FCM, Apple, Mozilla 등)로 암호화된 Web Push 요청을 보내는 클라이언트. */
public interface WebPushClient {

    /** VAPID 키가 설정되어 실제 발송이 가능하면 true. */
    boolean isEnabled();

    /** 단일 구독으로 페이로드 JSON을 보낸다. 예외를 밖으로 던지지 않고 결과로 돌려준다. */
    PushSendResult send(PushSubscription subscription, String payloadJson, PushUrgency urgency);
}
