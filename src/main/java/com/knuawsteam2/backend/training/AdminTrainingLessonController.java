package com.knuawsteam2.backend.training;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "관리자 훈련 문제", description = "행동요령 근거로 훈련 문제 후보를 만들고, 검수한 레슨과 문제를 저장한다")
@RestController
@RequestMapping("/api/admin/training")
@RequiredArgsConstructor
public class AdminTrainingLessonController {

    private final AdminLessonService adminLessonService;

    @Operation(
            summary = "섹션과 레슨 목록",
            description = """
                    관리자 화면에서 레슨을 넣을 섹션을 고르고, 이미 있는 레슨과 주제를 볼 때 쓴다.
                    섹션은 displayOrder, 레슨은 step 오름차순이다. 아이 진행 상태는 없다.
                    `Authorization: Bearer {accessToken}` 헤더가 필요하다.

                    | 상태 | code | 뜻 |
                    |---|---|---|
                    | 401 | UNAUTHORIZED | 토큰이 없거나 맞지 않아요 |
                    | 403 | FORBIDDEN | 관리자 토큰이 아니에요 |""")
    @GetMapping("/sections")
    public List<AdminSectionResponse> getSections() {
        return adminLessonService.getSections();
    }

    @Operation(
            summary = "섹션별 추천 주제 목록",
            description = """
                    관리자가 레슨 주제를 떠올리기 어려울 때 고를 수 있게, 섹션에 연결된 행동요령 원문의 소제목을
                    추천 주제로 돌려준다. AI를 부르지 않고 서버가 들고 있는 원문 목록에서 바로 응답한다.
                    이미 이 섹션의 레슨 주제로 쓴 항목은 `used: true`로 표시한다.
                    `Authorization: Bearer {accessToken}` 헤더가 필요하다.

                    | 상태 | code | 뜻 |
                    |---|---|---|
                    | 401 | UNAUTHORIZED | 토큰이 없거나 맞지 않아요 |
                    | 403 | FORBIDDEN | 관리자 토큰이 아니에요 |
                    | 404 | SECTION_NOT_FOUND | 섹션이 없어요 |""")
    @GetMapping("/sections/{sectionId}/topic-suggestions")
    public List<AdminTopicSuggestionResponse> getTopicSuggestions(@PathVariable Long sectionId) {
        return adminLessonService.getTopicSuggestions(sectionId);
    }

    @Operation(
            summary = "검수한 레슨과 문제 저장",
            description = """
                    검수를 끝낸 레슨과 문제 4개를 한 번에 저장한다. 레슨은 섹션의 마지막 단계 다음에 붙고,
                    저장하면 바로 아이 학습 경로에 보인다. `Authorization: Bearer {accessToken}` 헤더가 필요하다.
                    문제는 후보 생성 때와 같은 규칙으로 형식과 출처(근거 문장이 원문 파일에 있는지)를 다시 검사한다.
                    하나라도 실패하면 아무것도 저장하지 않고, `rejections`에 실패한 문제의 위치(`index`, 0부터)와 이유를 모두 담는다.

                    | 상태 | code | 뜻 |
                    |---|---|---|
                    | 400 | INVALID_INPUT | 제목이나 주제가 비었거나 너무 길어요, 문제가 4개가 아니에요 |
                    | 401 | UNAUTHORIZED | 토큰이 없거나 맞지 않아요 |
                    | 403 | FORBIDDEN | 관리자 토큰이 아니에요 |
                    | 404 | SECTION_NOT_FOUND | 섹션이 없어요 |
                    | 422 | INVALID_QUESTION | 검증을 통과하지 못한 문제가 있어요 |""")
    @PostMapping("/lessons")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminLessonResponse create(@Valid @RequestBody AdminLessonCreateRequest request) {
        return adminLessonService.create(request);
    }
}
