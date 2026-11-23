package com.knuawsteam2.backend.alert;

/** 새 재난 알림을 저장했을 때 발행하는 이벤트. */
public record DisasterAlertCreatedEvent(Long alertId, DisasterMessage message) {
}
