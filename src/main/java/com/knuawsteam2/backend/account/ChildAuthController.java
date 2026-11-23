package com.knuawsteam2.backend.account;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "아이 인증", description = "보호자가 받은 연결 코드로 아이 기기를 로그인한다")
@RestController
@RequestMapping("/api/auth/child")
@RequiredArgsConstructor
public class ChildAuthController {

    private final ChildAuthService childAuthService;

    @Operation(
            summary = "아이 로그인",
            description = """
                    보호자가 아이를 등록할 때 받은 6자리 연결 코드를 넣으면 아이용 access token을 돌려준다.
                    코드는 한 번만 쓸 수 있고, 아이 토큰은 30일 동안 유효하다.
                    코드가 없거나 만료됐거나 이미 썼으면 401(INVALID_LINK_CODE),
                    숫자 6자리가 아니면 400(INVALID_INPUT)을 돌려준다.""")
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody ChildLoginRequest request) {
        return childAuthService.login(request);
    }
}
