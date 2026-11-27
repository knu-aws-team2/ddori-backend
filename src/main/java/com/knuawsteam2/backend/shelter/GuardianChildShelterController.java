package com.knuawsteam2.backend.shelter;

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

@Tag(name = "보호자 아이 대피소", description = "보호자 토큰으로 내 아이 동네의 대피소를 보는 API")
@RestController
@RequestMapping("/api/guardians/me/children/{childId}/shelters")
@RequiredArgsConstructor
public class GuardianChildShelterController {

    private final ChildShelterService childShelterService;

    @Operation(
            summary = "내 아이 동네 대피소 목록",
            description = """
                    내 아이 지역의 지진 옥외대피소를 아이용 GET /api/children/me/shelters 와 같은 형식, 같은 값으로 돌려준다. 보호자 토큰이 필요하다.
                    지역이 없거나 데이터가 없는 지역의 아이는 빈 배열이다. 거리 계산과 가까운 순 정렬은 프론트엔드가 기기 안에서 한다.
                    내 아이가 아니거나 없는 아이면 404(CHILD_NOT_FOUND), 토큰이 없거나 토큰의 보호자가 없으면 401(UNAUTHORIZED), 아이나 관리자 토큰이면 403(FORBIDDEN)이다.""")
    @GetMapping
    public List<ShelterResponse> getSheltersForGuardian(@AuthenticationPrincipal Jwt jwt, @PathVariable Long childId) {
        return childShelterService.getSheltersForGuardian(JwtSubjects.userId(jwt), childId);
    }
}
