package com.knuawsteam2.backend.account;

import jakarta.validation.constraints.NotBlank;

/**
 * 로그인 요청. 가입 규칙(@Pattern 등)은 다시 검사하지 않는다.
 * 형식이 틀린 아이디도 "아이디 또는 비밀번호가 맞지 않아요"로 똑같이 응답하기 위해서다.
 */
public record LoginRequest(

        @NotBlank(message = "아이디를 입력해 주세요.")
        String loginId,

        @NotBlank(message = "비밀번호를 입력해 주세요.")
        String password
) {

    // 로그에 비밀번호 원문이 남지 않게 가린다.
    @Override
    public String toString() {
        return "LoginRequest[loginId=" + loginId + ", password=[PROTECTED]]";
    }
}
