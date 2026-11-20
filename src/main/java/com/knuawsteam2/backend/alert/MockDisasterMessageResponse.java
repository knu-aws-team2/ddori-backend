package com.knuawsteam2.backend.alert;

import io.swagger.v3.oas.annotations.media.Schema;

public record MockDisasterMessageResponse(
        @Schema(description = "재난 알림 id", example = "1")
        Long alertId,

        @Schema(description = "일련번호", example = "MOCK-demo-1")
        String serialNumber,

        @Schema(description = "이번 요청으로 새로 만들었으면 true, 같은 일련번호의 알림이 이미 있으면 false")
        boolean created) {

    static MockDisasterMessageResponse from(DisasterAlertService.ReceiveResult result) {
        return new MockDisasterMessageResponse(
                result.alert().getId(), result.alert().getSerialNumber(), result.created());
    }
}
