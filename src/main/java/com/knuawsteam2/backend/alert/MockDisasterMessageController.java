package com.knuawsteam2.backend.alert;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
            summary = "모의 재난문자 발생",
            description = """
                    재난문자 한 건을 받은 것처럼 재난 알림을 만든다.
                    serialNumber를 비우면 새 일련번호를 붙인다. 같은 serialNumber로 다시 보내면 알림을 새로 만들지 않는다.
                    새로 만들면 201, 이미 있던 알림이면 200을 돌려준다.""")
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

    // 실제 재난문자의 일련번호(SN)는 숫자라서, "MOCK-"으로 시작하면 겹치지 않는다.
    private String newSerialNumber() {
        return "MOCK-" + UUID.randomUUID();
    }
}
