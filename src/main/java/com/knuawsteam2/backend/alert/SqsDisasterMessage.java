package com.knuawsteam2.backend.alert;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/**
 * 수집 Lambda(lambda/collector.py)가 SQS에 넣는 메시지 본문. 필드는 {@link DisasterMessage}와 1:1로 맞춘다.
 * 길이 제한은 disaster_alert 테이블 컬럼 길이와 같다. 넘으면 저장할 때 실패해서 같은 메시지를 계속 다시 받게 된다.
 *
 * @param issuedAt ISO-8601 형식에 시간대를 붙인 값. 예: 2026-11-20T10:15:00+09:00
 */
record SqsDisasterMessage(
        @NotBlank @Size(max = 50) String serialNumber,
        @NotBlank String message,
        @NotBlank String regionName,
        @NotBlank @Size(max = 20) String emergencyStep,
        @NotBlank @Size(max = 30) String disasterType,
        @NotBlank String issuedAt) {

    DisasterMessage toDisasterMessage(Instant parsedIssuedAt) {
        return new DisasterMessage(serialNumber, message, regionName, emergencyStep, disasterType, parsedIssuedAt);
    }
}
