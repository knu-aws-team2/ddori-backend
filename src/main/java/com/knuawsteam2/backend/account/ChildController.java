package com.knuawsteam2.backend.account;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "아이 관리", description = "보호자가 아이 계정을 등록하고 조회한다")
@RestController
@RequestMapping("/api/guardians/me/children")
@RequiredArgsConstructor
public class ChildController {

    private final ChildService childService;

    @Operation(
            summary = "아이 등록",
            description = """
                    로그인한 보호자 아래에 아이 계정을 만들고, 아이 기기에서 입력할 6자리 연결 코드를 돌려준다.
                    코드는 10분 동안 쓸 수 있다. 보호자 토큰이 필요하다.
                    이름이 비었거나 20자를 넘으면 400(INVALID_INPUT), 토큰이 없으면 401(UNAUTHORIZED),
                    보호자가 아닌 토큰이면 403(FORBIDDEN)을 돌려준다.""")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ChildCreateResponse create(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ChildCreateRequest request) {
        // 어느 보호자의 아이인지는 요청 본문이 아니라 토큰에서 정한다.
        Long guardianId = Long.valueOf(jwt.getSubject());
        return childService.createChild(guardianId, request);
    }

    @Operation(
            summary = "내 아이 목록",
            description = "로그인한 보호자가 등록한 아이를 등록한 순서대로 돌려준다. 보호자 토큰이 필요하다.")
    @GetMapping
    public List<ChildResponse> list(@AuthenticationPrincipal Jwt jwt) {
        Long guardianId = Long.valueOf(jwt.getSubject());
        return childService.getChildren(guardianId);
    }
}
