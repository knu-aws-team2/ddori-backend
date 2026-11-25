package com.knuawsteam2.backend.account;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "관리자 인증", description = "관리자 로그인")
@RestController
@RequestMapping("/api/auth/admin")
@RequiredArgsConstructor
public class AdminAuthController {

    private final AdminAuthService adminAuthService;

    @Operation(
            summary = "관리자 로그인",
            description = """
                    아이디와 비밀번호가 맞으면 200과 access token을 돌려준다.
                    이후 관리자 API를 부를 때 `Authorization: Bearer {accessToken}` 헤더를 붙인다.
                    아이디가 없거나 비밀번호가 틀리면 둘 다 401(INVALID_CREDENTIALS)을 돌려준다.
                    빈 값이면 400(INVALID_INPUT)을 돌려준다.""")
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return adminAuthService.login(request);
    }
}
