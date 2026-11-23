package com.knuawsteam2.backend.account;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "보호자 인증", description = "보호자 가입과 로그인")
@RestController
@RequestMapping("/api/auth/guardian")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(
            summary = "보호자 가입",
            description = """
                    아이디는 영문 소문자와 숫자로 4~20자, 비밀번호는 8~64자, 이름은 20자 이하다.
                    가입하면 201과 보호자 id를 돌려준다.
                    입력값이 규칙에 맞지 않으면 400(INVALID_INPUT), 이미 있는 아이디면 409(DUPLICATE_LOGIN_ID)를 돌려준다.""")
    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public SignupResponse signup(@Valid @RequestBody SignupRequest request) {
        Long id = authService.signup(request);
        return new SignupResponse(id);
    }

    @Operation(
            summary = "보호자 로그인",
            description = """
                    아이디와 비밀번호가 맞으면 200과 access token을 돌려준다.
                    이후 API를 부를 때 `Authorization: Bearer {accessToken}` 헤더를 붙인다.
                    아이디가 없거나 비밀번호가 틀리면 둘 다 401(INVALID_CREDENTIALS)을 돌려준다.
                    빈 값이면 400(INVALID_INPUT)을 돌려준다.""")
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }
}
