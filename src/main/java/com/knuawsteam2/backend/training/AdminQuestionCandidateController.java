package com.knuawsteam2.backend.training;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "관리자 훈련 문제", description = "행동요령 근거로 훈련 문제 후보 만들기")
@RestController
@RequestMapping("/api/admin/training")
@RequiredArgsConstructor
public class AdminQuestionCandidateController {

    private final QuestionGenerationService generationService;

    @Operation(
            summary = "훈련 문제 후보 만들기",
            description = """
                    레슨 주제로 행동요령 근거를 찾고, 그 근거로 문제 후보를 만들어 검증한 결과를 돌려준다.
                    후보는 저장하지 않는다. 15초에서 20초쯤 걸린다. `Authorization: Bearer {accessToken}` 헤더가 필요하다.
                    요청 예시: `{"oxCount":2,"multipleChoiceCount":2,"orderingCount":0}`.
                    유형마다 0개에서 4개, 모두 합쳐 1개에서 6개를 요청할 수 있다.
                    응답의 `candidates`는 검증을 통과한 후보이고, 요청보다 적을 수 있다.
                    `rejections`에는 검증에서 빠진 문제의 유형과 이유가 들어 있다.

                    | 상태 | code | 뜻 |
                    |---|---|---|
                    | 400 | INVALID_INPUT | 문제 수가 범위를 벗어났어요 |
                    | 401 | UNAUTHORIZED | 토큰이 없거나 맞지 않아요 |
                    | 403 | FORBIDDEN | 관리자 토큰이 아니에요 |
                    | 404 | LESSON_NOT_FOUND | 레슨이 없어요 |
                    | 422 | GROUNDING_NOT_FOUND | 이 레슨 주제로 찾은 근거가 없어요 |
                    | 502 | QUESTION_GENERATION_FAILED | 근거 검색이나 문제 생성에 실패했어요 |
                    | 503 | QUESTION_GENERATION_UNAVAILABLE | 문제 생성기를 쓸 수 없어요 |""")
    @PostMapping("/lessons/{lessonId}/question-candidates")
    public QuestionCandidateResponse generate(
            @PathVariable Long lessonId, @Valid @RequestBody QuestionCandidateRequest request) {
        return generationService.generate(lessonId, request);
    }
}
