package com.knuawsteam2.backend.alert;

import com.knuawsteam2.backend.global.security.JwtSubjects;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "보호자 재난 알림", description = "보호자 토큰으로 쓰는 아이 응답 조회 API")
@RestController
@RequestMapping("/api/guardians/me/alerts")
@RequiredArgsConstructor
public class GuardianAlertController {

    private final GuardianAlertService guardianAlertService;

    @Operation(
            summary = "내 아이들의 최근 알림 응답",
            description = """
                    최근 7일 안에 아이 등록 이후로 발송된 알림 중 내 아이 지역에 해당하는 것을 최신순으로 최대 20건 돌려준다. 보호자 토큰이 필요하다.
                    알림마다 children 에 그 알림 지역에 맞고 알림 발송 시각 이전에 등록된 내 아이만 아이 id 오름차순으로 담는다. 지역이 없는 아이와 알림 발송 뒤에 등록된 아이는 빠진다.
                    reply 는 아이가 아직 응답하지 않았으면 null 이다.
                    remindCount 는 재알림 횟수, noResponseSince 는 처음 응답 없음으로 올라간 시각(첫 재알림 시각), lastRemindedAt 은 마지막 재알림 시각이다.
                    대상 줄이 없거나 재알림 전이면 0, null, null 이다. 아이가 응답한 뒤에도 그때까지의 값은 그대로 나온다.
                    아이가 없거나 해당 알림이 없으면 빈 배열이다.
                    토큰이 없거나 토큰의 보호자가 없으면 401(UNAUTHORIZED), 아이 토큰이면 403(FORBIDDEN)이다.""")
    @GetMapping
    public List<GuardianAlertResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return guardianAlertService.getAlerts(JwtSubjects.userId(jwt));
    }
}
