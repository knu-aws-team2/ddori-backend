package com.knuawsteam2.backend.push;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 서비스 워커로 전달되는 Web Push JSON 본문.
 * 잠금 화면에 노출될 수 있으므로 재난문자 원문과 위치 정보는 담지 않는다.
 * childId 는 아이별로 보내는 보호자 푸시에만 담고, 없으면 JSON 에서 뺀다.
 */
public record PushPayload(
        String type,
        Long alertId,
        @JsonInclude(JsonInclude.Include.NON_NULL) Long childId,
        String title,
        String body,
        String url) {
}
