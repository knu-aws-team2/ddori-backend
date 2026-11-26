package com.knuawsteam2.backend.qa;

import com.knuawsteam2.backend.global.security.JwtSubjects;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "아이 Q&A", description = "아이 토큰으로 쓰는 또또 질문 답변 API")
@RestController
@RequestMapping("/api/children/me/qa")
@RequiredArgsConstructor
public class ChildQaController {

    private final QaService qaService;

    @Operation(
            summary = "또또에게 질문하기",
            description = """
                    아이 질문(1자에서 200자)에 행동요령 원문을 근거로 또또가 답한다. 아이 토큰이 필요하다. 저장하지 않는다.
                    근거를 찾으면 grounded=true 와 함께 sources 에 출처(title, fileName, sourceUrl)와 원문 그대로의 인용(quotes, 한 번에 최대 3개, 각 120자 이하)을 담는다.
                    근거가 없으면 200 에 grounded=false, 고정 안내 문장, 빈 sources 를 돌려준다.
                    근거와 맞지 않는 답은 Guardrail이 막아 근거 없음(200)으로 답한다. 검사를 못 하면 502. 답 모델이 안전 이유로 거절해도 502가 아니라 근거 없음(200)으로 답한다.
                    오류는 빈 질문이나 200자 초과 400(INVALID_INPUT), 깨진 JSON 400(INVALID_REQUEST_BODY),
                    토큰이 없거나 토큰의 아이가 없으면 401(UNAUTHORIZED), 보호자나 관리자 토큰 403(FORBIDDEN),
                    검색이나 생성 실패 502(QA_ANSWER_FAILED), 생성기나 운영 Q&A Guardrail이 없으면 503(QA_UNAVAILABLE)이다.""")
    @PostMapping
    public QaResponse ask(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody QaRequest request) {
        return qaService.ask(JwtSubjects.userId(jwt), request.question());
    }
}
