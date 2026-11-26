package com.knuawsteam2.backend.alert;

import java.time.Instant;
import java.util.List;

/**
 * 보호자 스트림의 {@code alert-received} 이벤트 본문. 화면을 다시 불러오라는 신호로 쓴다.
 * 쉬운 말, 원문, 아이 이름은 담지 않는다. 화면은 {@code GET /api/guardians/me/alerts} 로 채운다.
 *
 * @param childIds 이 보호자의 아이 중 이 알림의 대상(재알림 대상과 같다). 아이 id 순.
 */
public record AlertReceivedMessage(
        Long alertId,
        String disasterType,
        Instant issuedAt,
        List<Long> childIds) {
}
