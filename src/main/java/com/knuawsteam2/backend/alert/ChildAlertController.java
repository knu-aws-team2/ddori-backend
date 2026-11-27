package com.knuawsteam2.backend.alert;

import com.knuawsteam2.backend.global.security.JwtSubjects;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "아이 재난 알림", description = "아이 토큰으로 쓰는 재난 알림 API")
@RestController
@RequestMapping("/api/children/me/alerts")
@RequiredArgsConstructor
public class ChildAlertController {

    private final ChildAlertService childAlertService;

    @Operation(
            summary = "내 지역 재난 알림 목록",
            description = """
                    최근 7일 안에 아이 등록 이후로 발송된 알림 중 아이 지역에 해당하는 것을 최신순으로 최대 20건 돌려준다. 아이 토큰이 필요하다.
                    변환이 끝나지 않았거나 실패한 알림은 재난 종류별 기본 문장을 easyMessage 로, 빈 목록을 terms 로 돌려준다.
                    remindCount 는 이 아이가 받은 재알림 횟수, lastRemindedAt 은 마지막 재알림 시각이다. 대상 줄이 없으면 0 과 null 이다.
                    지역이 없는 아이는 빈 목록이다. 토큰의 아이가 없으면 401(UNAUTHORIZED), 보호자 토큰이면 403(FORBIDDEN)이다.""")
    @GetMapping
    public List<ChildAlertResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return childAlertService.getAlerts(JwtSubjects.userId(jwt));
    }

    @Operation(
            summary = "재난 알림 한 건",
            description = """
                    최근 7일 안에 아이 등록 이후로 발송된 아이 지역 알림 한 건을 돌려준다. 목록과 같은 기간이다.
                    목록과 같은 필드(remindCount, lastRemindedAt 포함)에 myReply(이 아이가 남긴 응답, 없으면 null)와 actionCards(따라 하기 행동 카드)를 더한다.
                    actionCards 는 재난 종류로 고른 카드를 step 순서로 담는다. 카드가 없는 재난 종류면 빈 배열이다.
                    없는 알림, 내 지역이 아닌 알림, 7일이 지난 알림, 아이 등록 이전에 발송된 알림, 지역이 없는 아이는 모두 404(ALERT_NOT_FOUND)이다.
                    토큰의 아이가 없으면 401(UNAUTHORIZED), 보호자 토큰이면 403(FORBIDDEN)이다.""")
    @GetMapping("/{alertId}")
    public ChildAlertDetailResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long alertId) {
        return childAlertService.getAlert(JwtSubjects.userId(jwt), alertId);
    }
}
