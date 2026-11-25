package com.knuawsteam2.backend.shelter;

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

@Tag(name = "아이 대피소", description = "아이 토큰으로 쓰는 대피소 API")
@RestController
@RequestMapping("/api/children/me/shelters")
@RequiredArgsConstructor
public class ChildShelterController {

    private final ChildShelterService childShelterService;

    @Operation(
            summary = "우리 동네 대피소 목록",
            description = """
                    아이 지역의 지진 옥외대피소(운동장, 공원)를 이름 순서대로 돌려준다. 아이 토큰이 필요하다.
                    지금은 시연 지역인 대구광역시 북구에만 데이터가 있다. 다른 지역이나 지역이 없는 아이는 빈 배열이다.
                    아이 위치는 받지 않는다. 거리 계산과 가까운 순 정렬은 프론트엔드가 기기 안에서 한다.
                    토큰의 아이가 없으면 401(UNAUTHORIZED), 보호자나 관리자 토큰이면 403(FORBIDDEN)이다.""")
    @GetMapping
    public List<ShelterResponse> getShelters(@AuthenticationPrincipal Jwt jwt) {
        return childShelterService.getShelters(JwtSubjects.userId(jwt));
    }
}
