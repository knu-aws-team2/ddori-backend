package com.knuawsteam2.backend.alert;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "모의 재난문자", description = "시연용으로 재난문자를 직접 발생시킨다.")
@RestController
@RequestMapping("/api/mock/disaster-messages")
@RequiredArgsConstructor
public class MockDisasterMessageController {

    private final DisasterAlertService disasterAlertService;

    @Operation(
            summary = "최근 모의 재난문자 목록 조회",
            description = """
                    일련번호가 MOCK-으로 시작하는 최근 모의 재난문자 최대 20건을 최신순으로 돌려준다.
                    쉬운 말 변환 상태(PENDING, DONE, FAILED)와 변환된 쉬운 말, 단어 풀이를 함께 확인할 수 있다.
                    관리자 토큰이 필요하다. 토큰이 없으면 401, 관리자가 아닌 토큰(보호자, 아이)이면 403을 돌려준다.""")
    @GetMapping
    public List<MockDisasterMessageItemResponse> listMockMessages() {
        return disasterAlertService.listRecentMockAlerts().stream()
                .map(MockDisasterMessageItemResponse::from)
                .toList();
    }

    @Operation(
            summary = "모의 재난문자 발생",
            description = """
                    재난문자 한 건을 받은 것처럼 재난 알림을 만든다.
                    serialNumber를 비우면 새 일련번호를 붙인다. 넣을 때는 MOCK-으로 시작해야 한다.
                    같은 serialNumber로 다시 보내면 알림을 새로 만들지 않는다.
                    새로 만들면 201, 이미 있던 알림이면 200을 돌려준다.
                    새 알림이면 쉬운 말 변환을 비동기로 시작한다.
                    관리자 토큰이 필요하다. 토큰이 없으면 401, 관리자가 아닌 토큰(보호자, 아이)이면 403을 돌려준다.""")
    // Swagger의 Try it out 기본값에 serialNumber가 들어가면 두 번째 실행부터 알림이 안 생긴다. 그래서 serialNumber 없는 예시를 따로 둔다.
    @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = @ExampleObject(
            name = "새 알림 만들기",
            value = """
                    {
                      "message": "[행정안전부] 오늘 10:12 대구 북구 북쪽 4km 지역 규모 3.5 지진 발생. 낙하물로부터 몸 보호에 유의 바랍니다.",
                      "regionName": "대구광역시 북구",
                      "emergencyStep": "긴급재난",
                      "disasterType": "지진"
                    }""")))
    @PostMapping
    public ResponseEntity<MockDisasterMessageResponse> create(@Valid @RequestBody MockDisasterMessageRequest request) {
        DisasterMessage message = new DisasterMessage(
                request.serialNumber() != null ? request.serialNumber() : newSerialNumber(),
                request.message(),
                request.regionName(),
                request.emergencyStep(),
                request.disasterType(),
                Instant.now());

        DisasterAlertService.ReceiveResult result = disasterAlertService.receive(message);

        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(MockDisasterMessageResponse.from(result));
    }

    private String newSerialNumber() {
        return "MOCK-" + UUID.randomUUID();
    }
}
