package com.knuawsteam2.backend.account;

import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;
import com.knuawsteam2.backend.global.security.JwtSubjects;
import com.knuawsteam2.backend.training.TrainingLessonCompletionRepository;
import com.knuawsteam2.backend.training.TrainingLevel;
import com.knuawsteam2.backend.training.TrainingRewardPolicy;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "아이", description = "아이 토큰으로 쓰는 API")
@RestController
@RequestMapping("/api/children/me")
@RequiredArgsConstructor
public class ChildMeController {

    private final ChildRepository childRepository;
    private final TrainingLessonCompletionRepository trainingLessonCompletionRepository;

    @Operation(
            summary = "아이 내 정보",
            description = """
                    로그인한 아이의 이름, 지역, 훈련 누적 포인트(totalPoints), 레벨(level), 칭호(levelTitle)를 돌려준다. 아이 토큰이 필요하다.
                    지역이 없던 시절에 만든 아이는 regionName 이 null 이다.
                    토큰은 유효한데 아이가 없으면 401(UNAUTHORIZED), 보호자 토큰이면 403(FORBIDDEN)을 돌려준다.""")
    @GetMapping
    @Transactional(readOnly = true)
    public ChildMeResponse me(@AuthenticationPrincipal Jwt jwt) {
        Long childId = JwtSubjects.userId(jwt);
        Child child = childRepository.findById(childId)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
        int totalPoints = trainingLessonCompletionRepository.sumPointsEarnedByChildId(childId);
        TrainingLevel level = TrainingRewardPolicy.calculateLevel(totalPoints);
        return ChildMeResponse.of(child, totalPoints, level);
    }
}
