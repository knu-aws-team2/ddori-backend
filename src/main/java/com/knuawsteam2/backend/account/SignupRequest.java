package com.knuawsteam2.backend.account;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SignupRequest(

        @NotBlank(message = "아이디를 입력해 주세요.")
        @Pattern(regexp = "^[a-z0-9]{4,20}$", message = "아이디는 영문 소문자와 숫자로 4~20자여야 해요.")
        String loginId,

        // BCrypt는 72바이트까지만 해시한다. 한 글자가 1바이트인 ASCII 출력 문자(공백 제외)만 받아 64바이트를 넘지 않게 한다.
        @NotBlank(message = "비밀번호를 입력해 주세요.")
        @Pattern(regexp = "^[\\x21-\\x7E]{8,64}$", message = "비밀번호는 영문, 숫자, 특수문자로 8~64자여야 해요.")
        String password,

        @NotBlank(message = "이름을 입력해 주세요.")
        @Size(max = 20, message = "이름은 20자 이하여야 해요.")
        String name
) {

    // 로그에 비밀번호 원문이 남지 않게 가린다.
    @Override
    public String toString() {
        return "SignupRequest[loginId=" + loginId + ", password=[PROTECTED], name=" + name + "]";
    }
}
