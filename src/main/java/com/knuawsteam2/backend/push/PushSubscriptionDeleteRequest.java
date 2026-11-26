package com.knuawsteam2.backend.push;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Web Push 구독 삭제 요청")
public record PushSubscriptionDeleteRequest(
        @Schema(description = "삭제할 브라우저 푸시 서비스 endpoint URL", example = "https://fcm.googleapis.com/fcm/send/example")
        @NotBlank(message = "구독 endpoint를 입력해 주세요.")
        @Size(max = 2048, message = "구독 endpoint가 너무 길어요.")
        String endpoint) {
}
