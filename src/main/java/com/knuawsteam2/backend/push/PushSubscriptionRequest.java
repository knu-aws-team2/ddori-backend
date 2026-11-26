package com.knuawsteam2.backend.push;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.net.URI;

@Schema(description = "Web Push 구독 등록 요청")
public record PushSubscriptionRequest(
        @Schema(description = "브라우저 푸시 서비스 endpoint URL (https)", example = "https://fcm.googleapis.com/fcm/send/example")
        @NotBlank(message = "구독 endpoint를 입력해 주세요.")
        @Size(max = 2048, message = "구독 endpoint가 너무 길어요.")
        String endpoint,

        @Schema(description = "브라우저가 발급한 암호화 키")
        @NotNull(message = "구독 키 정보를 입력해 주세요.")
        @Valid
        Keys keys) {

    @AssertTrue(message = "구독 endpoint는 https 주소여야 해요.")
    @Schema(hidden = true)
    public boolean isValidEndpointUri() {
        if (endpoint == null || endpoint.isBlank()) {
            return true;
        }
        try {
            URI uri = URI.create(endpoint.trim());
            return "https".equalsIgnoreCase(uri.getScheme())
                    && uri.getHost() != null
                    && !uri.getHost().isBlank()
                    && uri.getUserInfo() == null;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    @Schema(description = "Web Push 암호화 키")
    public record Keys(
            @Schema(description = "P-256 공개키(Base64URL)")
            @NotBlank(message = "p256dh 키를 입력해 주세요.")
            @Size(max = 255, message = "p256dh 키가 너무 길어요.")
            String p256dh,

            @Schema(description = "인증 비밀값(Base64URL)")
            @NotBlank(message = "auth 키를 입력해 주세요.")
            @Size(max = 255, message = "auth 키가 너무 길어요.")
            String auth) {
    }
}
