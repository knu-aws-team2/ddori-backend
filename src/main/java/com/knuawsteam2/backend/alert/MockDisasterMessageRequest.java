package com.knuawsteam2.backend.alert;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record MockDisasterMessageRequest(
        // 실제 재난문자의 일련번호(SN)는 숫자다. MOCK-으로 시작하게 강제해서 모의 문자가 실제 문자 번호를 차지하지 않게 한다.
        @Schema(description = "일련번호. 비우면 서버가 MOCK-으로 시작하는 번호를 붙인다. 중복 제거를 시연할 때만 MOCK-으로 시작하는 값을 넣는다.",
                example = "MOCK-demo-1", nullable = true)
        @Size(max = 50)
        @Pattern(regexp = "MOCK-\\S+", message = "일련번호는 MOCK-으로 시작하고 공백이 없어야 합니다.")
        String serialNumber,

        @Schema(description = "재난문자 내용",
                example = "[행정안전부] 오늘 10:12 대구 북구 북쪽 4km 지역 규모 3.5 지진 발생. 낙하물로부터 몸 보호에 유의 바랍니다.")
        @NotBlank
        String message,

        @Schema(description = "수신 지역명. 여러 지역은 쉼표로 구분한다.", example = "대구광역시 북구")
        @NotBlank
        String regionName,

        @Schema(description = "긴급단계명", example = "긴급재난", allowableValues = {"위급재난", "긴급재난", "안전안내"})
        @NotBlank
        @Pattern(regexp = "위급재난|긴급재난|안전안내", message = "긴급단계는 위급재난, 긴급재난, 안전안내 중 하나입니다.")
        String emergencyStep,

        @Schema(description = "재해구분명", example = "지진")
        @NotBlank
        @Size(max = 30)
        String disasterType) {
}
