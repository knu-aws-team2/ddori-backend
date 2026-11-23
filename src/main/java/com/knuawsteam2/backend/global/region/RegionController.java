package com.knuawsteam2.backend.global.region;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "지역", description = "선택할 수 있는 지역 목록")
@RestController
@RequestMapping("/api/regions")
@RequiredArgsConstructor
public class RegionController {

    private final RegionCatalog regionCatalog;

    @Operation(summary = "지역 목록", description = "시도별로 묶은 지역 목록을 돌려준다. 로그인한 사용자면 역할과 상관없이 볼 수 있다.")
    @GetMapping
    public List<RegionGroup> list() {
        return regionCatalog.all();
    }
}
