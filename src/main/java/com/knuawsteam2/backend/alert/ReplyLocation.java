package com.knuawsteam2.backend.alert;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * 응답에 붙는 위치. WGS84 십진 도, 정확도는 미터.
 * 요청, 엔티티, 응답에서 같이 쓴다.
 */
public record ReplyLocation(
        @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
        @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude,
        @PositiveOrZero Double accuracyMeters) {
}
