package com.knuawsteam2.backend.alert;

import com.knuawsteam2.backend.global.security.JwtSubjects;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "아이 재난 알림")
@RestController
@RequestMapping("/api/children/me/alerts")
@RequiredArgsConstructor
public class ChildAlertReplyController {

    private final AlertReplyService alertReplyService;

    @Operation(
            summary = "재난 알림에 응답 저장",
            description = """
                    "괜찮아요"(SAFE) 또는 "도와줘요"(HELP)를 저장한다. (아이, 알림)마다 한 줄이고 마지막 값이 지금 상태다.
                    처음이든 바꾼 것이든 같은 값이든 200이다. 같은 값을 다시 보내면 respondedAt 이 바뀌지 않는다.
                    위치(location)는 HELP 에만 붙이고 없어도 저장한다. HELP 를 위치 없이 다시 보내면 이전 위치가 남고,
                    SAFE 로 바꾸면 위치가 지워진다.
                    오류: status 없음, 위도(-90~90)나 경도(-180~180) 범위 밖, 위도나 경도 하나만 보냄, accuracyMeters 음수는
                    400(INVALID_INPUT). status 가 SAFE, HELP 밖이거나 JSON 형식 오류는 400(INVALID_REQUEST_BODY).
                    SAFE 에 location 을 보내면 400(LOCATION_NOT_ALLOWED).
                    없는 알림, 내 지역이 아닌 알림, 7일이 지난 알림, 아이 등록 이전에 발송된 알림, 지역이 없는 아이는 404(ALERT_NOT_FOUND)이고 저장하지 않는다.
                    토큰의 아이가 없으면 401(UNAUTHORIZED), 보호자 토큰이면 403(FORBIDDEN)이다.""")
    @PutMapping("/{alertId}/reply")
    public AlertReplyResponse reply(
            @AuthenticationPrincipal Jwt jwt, @PathVariable Long alertId, @Valid @RequestBody AlertReplyRequest request) {
        return alertReplyService.reply(JwtSubjects.userId(jwt), alertId, request);
    }
}
