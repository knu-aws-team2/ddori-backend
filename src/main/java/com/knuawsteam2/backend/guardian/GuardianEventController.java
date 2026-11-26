package com.knuawsteam2.backend.guardian;

import com.knuawsteam2.backend.global.security.JwtSubjects;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Tag(name = "보호자 실시간", description = "보호자 화면에 재난 알림·아이 응답·재알림을 바로 보내는 SSE 스트림")
@RestController
@RequiredArgsConstructor
public class GuardianEventController {

    private final GuardianEventEmitters emitters;

    @Operation(
            summary = "보호자 실시간 이벤트 스트림",
            description = """
                    SSE(text/event-stream) 스트림을 연다. 보호자 토큰이 필요하고 Authorization 헤더로만 받는다(쿼리 토큰 없음).
                    연결 직후 connected 이벤트(data {})를 보낸다.
                    재난 알림이 새로 생기면 대상 아이의 보호자에게 alert-received 이벤트(alertId, disasterType, issuedAt, childIds)를 보낸다. 받으면 GET /api/guardians/me/alerts 를 다시 불러 화면을 채운다.
                    아이가 응답하면 reply-changed 이벤트를 보낸다.
                    응답 없는 아이를 재알림하면 no-response 이벤트(alertId, childId, remindCount, maxRemindCount, remindedAt, last)를 보낸다. 같은 아이의 reply 가 있으면 응답을 우선한다.
                    15초마다 연결 유지용 주석(":ping")을 보낸다. ":"로 시작하는 줄은 무시한다. respondedAt 은 문자열이 아니라 날짜와 시각으로 파싱해 비교한다. 서버는 30분이 지나면 연결을 끝낸다.
                    id 필드와 Last-Event-ID는 쓰지 않는다. 연결이 끊기거나 끝나면 다시 연결하고 GET /api/guardians/me/alerts 를 다시 불러 놓친 응답을 채운다.
                    스트림이 끝나지 않으므로 Swagger UI의 Try it out은 응답이 끝나지 않는다.
                    토큰이 없으면 401(UNAUTHORIZED), 아이 토큰이면 403(FORBIDDEN)이고 스트림이 열리기 전에 JSON으로 응답한다.""")
    @GetMapping(path = "/api/guardians/me/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter events(@AuthenticationPrincipal Jwt jwt) {
        return emitters.register(JwtSubjects.userId(jwt));
    }
}
