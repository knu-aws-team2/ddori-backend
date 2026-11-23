package com.knuawsteam2.backend.account;

import com.knuawsteam2.backend.global.region.ValidRegion;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChildCreateRequest(

        @NotBlank(message = "아이 이름을 입력해 주세요.")
        @Size(max = 20, message = "이름은 20자 이하여야 해요.")
        String name,

        @NotBlank(message = "지역을 골라 주세요.")
        @ValidRegion
        String regionName
) {
}
