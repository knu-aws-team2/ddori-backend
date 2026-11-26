package com.knuawsteam2.backend.push;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "VAPID 공개키 응답")
public record PushPublicKeyResponse(
        @Schema(description = "URL-safe Base64로 인코딩된 VAPID 공개키")
        String publicKey) {
}
