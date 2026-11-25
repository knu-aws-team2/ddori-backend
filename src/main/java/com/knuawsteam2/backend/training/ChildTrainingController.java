package com.knuawsteam2.backend.training;

import com.knuawsteam2.backend.global.security.JwtSubjects;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "아이 훈련", description = "아이 토큰으로 쓰는 훈련 API")
@RestController
@RequestMapping("/api/children/me/training")
@RequiredArgsConstructor
public class ChildTrainingController {

    private final TrainingPathService trainingPathService;
    private final TrainingLessonService trainingLessonService;
    private final TrainingCompletionService trainingCompletionService;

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

    @Operation(
            summary = "레슨 문제 조회",
            description = """
                    레슨 한 건의 정보와 검수 완료된 문제 목록(정답, 해설 포함)을 questionOrder 순서대로 돌려준다. 아이 토큰이 필요하다.
                    채점과 틀린 문제 다시 풀기는 프론트엔드가 처리한다.
                    정답 위치가 드러나지 않게 MULTIPLE_CHOICE와 ORDERING의 options는 내려줄 때 섞는다. OX는 섞지 않고 저장된 순서 그대로 내려준다(시드는 ["O", "X"]).
                    ORDERING의 answer는 올바른 순서이며, options는 answer와 다른 순서로 내려준다.
                    AVAILABLE 또는 COMPLETED 상태의 레슨만 조회할 수 있다. LOCKED 레슨은 403(LESSON_LOCKED), 없는 레슨은 404(LESSON_NOT_FOUND)이다.
                    토큰의 아이가 없으면 401(UNAUTHORIZED), 보호자나 관리자 토큰이면 403(FORBIDDEN)이다.""")
    @GetMapping("/lessons/{lessonId}")
    public TrainingLessonDetailResponse getLesson(
            @AuthenticationPrincipal Jwt jwt, @PathVariable Long lessonId) {
        return trainingLessonService.getLesson(JwtSubjects.userId(jwt), lessonId);
    }

    @Operation(
            summary = "레슨 완료 처리",
            description = """
                    레슨의 모든 문제를 맞힌 뒤 호출한다. 아이 토큰이 필요하다.
                    요청의 wrongQuestionIds에는 처음에 틀린 문제 id 목록을 보낸다(한 번에 다 맞혔으면 빈 배열).
                    최초 완료 시 처음 틀린 문제 수에 따라 포인트를 지급한다(0개 15P, 1개 10P, 2개 이상 8P). 이미 완료한 레슨을 다시 완료하면 0P다.
                    오답 목록은 최초 완료와 재완료 모두 누적 기록한다.
                    총 포인트로 레벨(30P당 1레벨)과 칭호를 계산하고, 생애 첫 완료(준비 새싹) 또는 섹션 3개 완료 배지를 새로 받으면 newBadge에 담는다.
                    wrongQuestionIds가 없거나 null 요소, 다른 레슨의 문제 id가 있으면 400(INVALID_INPUT), 본문이 없거나 JSON 형식 오류는 400(INVALID_REQUEST_BODY)이다. 잠긴 레슨은 403(LESSON_LOCKED), 없는 레슨은 404(LESSON_NOT_FOUND)이다.
                    토큰의 아이가 없으면 401(UNAUTHORIZED), 보호자나 관리자 토큰이면 403(FORBIDDEN)이다.""")
    @PostMapping("/lessons/{lessonId}/completion")
    public CompleteLessonResponse completeLesson(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long lessonId,
            @Valid @RequestBody CompleteLessonRequest request) {
        return trainingCompletionService.complete(JwtSubjects.userId(jwt), lessonId, request);
    }
}
