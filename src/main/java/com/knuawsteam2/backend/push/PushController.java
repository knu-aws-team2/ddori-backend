package com.knuawsteam2.backend.push;

import com.knuawsteam2.backend.global.security.JwtSubjects;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Web Push", description = "아이와 보호자 기기의 Web Push 구독 등록·삭제와 VAPID 공개키 조회")
@RestController
@RequestMapping("/api/push")
@RequiredArgsConstructor
public class PushController {

    private final PushSubscriptionService pushSubscriptionService;

    @Operation(
            summary = "VAPID 공개키 조회",
            description = """
                    브라우저가 PushManager.subscribe에 넘길 VAPID 공개키를 돌려준다.
                    아이 토큰과 보호자 토큰으로 부를 수 있고, 관리자 토큰은 403(FORBIDDEN)이다.
                    서버에 VAPID 키가 설정되지 않았으면 503(PUSH_UNAVAILABLE)이다.""")
    @GetMapping("/public-key")
    public PushPublicKeyResponse publicKey() {
        return pushSubscriptionService.publicKey();
    }

    @Operation(
            summary = "Web Push 구독 저장",
            description = """
                    현재 토큰의 아이 또는 보호자에게 기기 구독(endpoint, keys.p256dh, keys.auth)을 저장한다.
                    같은 endpoint가 이미 있으면 주인과 키를 덮어쓴다.
                    아이 토큰과 보호자 토큰으로 부를 수 있고, 관리자 토큰은 403(FORBIDDEN)이다.""")
    @PutMapping("/subscriptions")
    public ResponseEntity<Void> saveSubscription(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody PushSubscriptionRequest request) {
        pushSubscriptionService.save(JwtSubjects.role(jwt), JwtSubjects.userId(jwt), request);
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Web Push 구독 삭제",
            description = """
                    현재 토큰의 아이 또는 보호자에게 등록된 해당 endpoint 구독을 지운다. 로그아웃할 때 부른다.
                    이미 지워졌거나 다른 사용자의 구독이어도 204를 돌려준다.
                    아이 토큰과 보호자 토큰으로 부를 수 있고, 관리자 토큰은 403(FORBIDDEN)이다.""")
    @DeleteMapping("/subscriptions")
    public ResponseEntity<Void> deleteSubscription(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody PushSubscriptionDeleteRequest request) {
        pushSubscriptionService.delete(JwtSubjects.role(jwt), JwtSubjects.userId(jwt), request.endpoint());
        return ResponseEntity.noContent().build();
    }
}
