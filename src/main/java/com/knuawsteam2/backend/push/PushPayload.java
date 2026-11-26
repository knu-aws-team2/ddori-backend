package com.knuawsteam2.backend.push;

/**
 * 서비스 워커로 전달되는 Web Push JSON 본문.
 * 잠금 화면에 노출될 수 있으므로 재난문자 원문과 위치 정보는 담지 않는다.
 */
public record PushPayload(
        String type,
        Long alertId,
        String title,
        String body,
        String url) {
}
