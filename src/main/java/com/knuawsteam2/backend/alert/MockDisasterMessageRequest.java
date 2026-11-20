package com.knuawsteam2.backend.alert;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record MockDisasterMessageRequest(
        @Schema(description = "일련번호. 비우면 서버가 MOCK-으로 시작하는 번호를 붙인다. 중복 제거를 시연할 때만 넣는다.",
                example = "MOCK-demo-1", nullable = true)
        @Size(max = 50)
        @Pattern(regexp = ".*\\S.*", message = "일련번호를 넣을 때는 공백만 넣을 수 없습니다.")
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
        @Size(max = 20)
        String emergencyStep,

        @Schema(description = "재해구분명", example = "지진")
        @NotBlank
        @Size(max = 30)
        String disasterType) {
}
