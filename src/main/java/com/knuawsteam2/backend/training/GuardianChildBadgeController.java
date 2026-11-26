package com.knuawsteam2.backend.training;

import com.knuawsteam2.backend.account.ChildService;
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

@Tag(name = "보호자 아이 배지", description = "보호자 토큰으로 내 아이의 배지를 보는 API")
@RestController
@RequestMapping("/api/guardians/me/children/{childId}/badges")
@RequiredArgsConstructor
public class GuardianChildBadgeController {

    private final ChildService childService;
    private final ChildBadgeService childBadgeService;

    @Operation(
            summary = "내 아이 배지 목록 조회",
            description = """
                    내 아이의 훈련 배지 5종을 아이용 GET /api/children/me/badges 와 같은 형식, 같은 값으로 돌려준다. 보호자 토큰이 필요하다.
                    내 아이가 아니거나 없는 아이면 404(CHILD_NOT_FOUND), 토큰이 없으면 401(UNAUTHORIZED), 아이나 관리자 토큰이면 403(FORBIDDEN)이다.""")
    @GetMapping
    public List<ChildBadgeResponse> getBadges(@AuthenticationPrincipal Jwt jwt, @PathVariable Long childId) {
        // 배지 계산은 아이용과 같은 서비스를 쓴다. 그 전에 경로의 아이가 토큰 보호자의 아이인지 확인한다.
        childService.checkOwnChild(JwtSubjects.userId(jwt), childId);
        return childBadgeService.getBadges(childId);
    }
}
