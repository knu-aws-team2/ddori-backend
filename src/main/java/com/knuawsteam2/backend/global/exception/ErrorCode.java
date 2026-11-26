package com.knuawsteam2.backend.global.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값이 올바르지 않아요."),
    INVALID_REQUEST_BODY(HttpStatus.BAD_REQUEST, "요청 형식이 올바르지 않아요."),
    LOCATION_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "괜찮아요에는 위치를 보내지 않아요."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "로그인이 필요해요."),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "아이디 또는 비밀번호가 맞지 않아요."),
    INVALID_LINK_CODE(HttpStatus.UNAUTHORIZED, "연결 코드가 맞지 않거나 만료됐어요. 보호자에게 새 코드를 받아 주세요."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "이 기능을 사용할 권한이 없어요."),
    LESSON_LOCKED(HttpStatus.FORBIDDEN, "앞 단계를 먼저 끝내야 풀 수 있어요."),
    CHILD_NOT_FOUND(HttpStatus.NOT_FOUND, "아이를 찾을 수 없어요."),
    ALERT_NOT_FOUND(HttpStatus.NOT_FOUND, "재난 알림을 찾을 수 없어요."),
    LESSON_NOT_FOUND(HttpStatus.NOT_FOUND, "훈련 레슨을 찾을 수 없어요."),
    SECTION_NOT_FOUND(HttpStatus.NOT_FOUND, "훈련 섹션을 찾을 수 없어요."),
    DUPLICATE_LOGIN_ID(HttpStatus.CONFLICT, "이미 사용 중인 아이디예요."),
    GROUNDING_NOT_FOUND(HttpStatus.UNPROCESSABLE_CONTENT, "이 주제로 찾은 행동요령 근거가 없어요."),
    INVALID_QUESTION(HttpStatus.UNPROCESSABLE_CONTENT, "검증을 통과하지 못한 문제가 있어요."),
    QUESTION_GENERATION_FAILED(HttpStatus.BAD_GATEWAY, "문제를 만들지 못했어요. 잠시 후 다시 시도해 주세요."),
    QUESTION_GENERATION_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "지금은 문제 생성을 쓸 수 없어요."),
    QA_ANSWER_FAILED(HttpStatus.BAD_GATEWAY, "답을 만들지 못했어요. 잠시 후 다시 물어봐요."),
    QA_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "지금은 또또에게 물어볼 수 없어요."),
    PUSH_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "지금은 푸시 알림을 쓸 수 없어요."),
    VOICE_SYNTHESIS_FAILED(HttpStatus.BAD_GATEWAY, "지금은 소리로 읽어 줄 수 없어요. 잠시 후 다시 눌러 봐요."),
    VOICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "지금은 소리로 읽어 줄 수 없어요."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버에서 문제가 생겼어요. 잠시 후 다시 시도해 주세요.");

    private final HttpStatus status;
    private final String message;
}
