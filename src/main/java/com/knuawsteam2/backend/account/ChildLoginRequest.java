package com.knuawsteam2.backend.account;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ChildLoginRequest(

        @NotBlank(message = "연결 코드를 입력해 주세요.")
        @Pattern(regexp = "^\\d{6}$", message = "연결 코드는 숫자 6자리예요.")
        String linkCode
) {
}
