package com.knuawsteam2.backend.training;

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

@Tag(name = "아이 배지", description = "아이 토큰으로 쓰는 배지 API")
@RestController
@RequestMapping("/api/children/me/badges")
@RequiredArgsConstructor
public class ChildBadgeController {

    private final ChildBadgeService childBadgeService;

    @Operation(
            summary = "내 배지 목록 조회",
            description = """
                    전체 훈련 배지 5종을 id 순서대로 돌려준다. 아이 토큰이 필요하다.
                    획득한 배지는 earned=true와 earnedAt이 채워지고, 아직 못 받은 배지는 earned=false, earnedAt=null이다.
                    currentLessonCount는 해당 배지 조건에 대해 현재까지 완료한 레슨 수이며, requiredLessonCount를 넘지 않는다.
                    토큰의 아이가 없으면 401(UNAUTHORIZED), 보호자나 관리자 토큰이면 403(FORBIDDEN)이다.""")
    @GetMapping
    public List<ChildBadgeResponse> getBadges(@AuthenticationPrincipal Jwt jwt) {
        return childBadgeService.getBadges(JwtSubjects.userId(jwt));
    }
}
