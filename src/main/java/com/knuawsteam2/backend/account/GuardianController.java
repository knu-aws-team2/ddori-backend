package com.knuawsteam2.backend.account;

import com.knuawsteam2.backend.global.security.JwtSubjects;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "보호자", description = "로그인한 보호자 정보")
@RestController
@RequestMapping("/api/guardians")
@RequiredArgsConstructor
public class GuardianController {

    private final GuardianService guardianService;

    @Operation(
            summary = "내 정보 조회",
            description = """
                    로그인한 보호자의 정보를 돌려준다. `Authorization: Bearer {accessToken}` 헤더가 필요하다.
                    토큰이 없거나 잘못됐거나 만료되면 401(UNAUTHORIZED)을 돌려준다.""")
    @GetMapping("/me")
    public GuardianResponse me(@AuthenticationPrincipal Jwt jwt) {
        // 토큰의 sub가 보호자 id다. 요청에서 id를 받지 않으므로 남의 정보를 볼 수 없다.
        Long guardianId = JwtSubjects.userId(jwt);
        return guardianService.getGuardian(guardianId);
    }
}
