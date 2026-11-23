package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.global.region.RegionCatalog;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class RegionCatalogMatcherConsistencyTest {

    @Test
    void 목록의_모든_지역은_자기_이름과_시도_전체_알림을_받는다() {
        RegionCatalog catalog = new RegionCatalog(JsonMapper.builder().build());
        List<String> failures = new ArrayList<>();

        catalog.all().forEach(group -> group.regions().forEach(region -> {
            if (!RegionMatcher.matches(region, region)) {
                failures.add("자기 이름 불일치: " + region);
            }
            if (!RegionMatcher.matches(group.sido() + " 전체", region)) {
                failures.add("시도 전체 불일치: " + group.sido() + " 전체 -> " + region);
            }
        }));

        assertThat(catalog.all()).isNotEmpty();
        assertThat(failures).isEmpty();
    }
}
