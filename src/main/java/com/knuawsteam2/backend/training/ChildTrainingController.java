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

@Tag(name = "아이 훈련", description = "아이 토큰으로 쓰는 훈련 API")
@RestController
@RequestMapping("/api/children/me/training")
@RequiredArgsConstructor
public class ChildTrainingController {

    private final TrainingPathService trainingPathService;

    @Operation(
            summary = "내 훈련 학습 경로 조회",
            description = """
                    재난 유형별 섹션 목록과 섹션 안의 레슨 목록을 순서대로 돌려준다. 아이 토큰이 필요하다.
                    각 섹션에는 완료한 레슨 수(completedLessonCount)와 전체 레슨 수(totalLessonCount)가 담긴다.
                    레슨 상태(status)는 완료 기록을 바탕으로 계산한다: 완료한 레슨은 COMPLETED, 미완료 중 첫 번째 레슨은 AVAILABLE, 나머지는 LOCKED다.
                    토큰의 아이가 없으면 401(UNAUTHORIZED), 보호자 토큰이면 403(FORBIDDEN)이다.""")
    @GetMapping("/sections")
    public List<TrainingSectionResponse> getSections(@AuthenticationPrincipal Jwt jwt) {
        return trainingPathService.getSections(JwtSubjects.userId(jwt));
    }
}
