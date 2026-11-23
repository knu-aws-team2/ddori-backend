package com.knuawsteam2.backend.global.region;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class RegionCatalogTest {

    private final RegionCatalog catalog = new RegionCatalog(JsonMapper.builder().build());

    @Test
    void 시도_16개가_파일_순서대로_있다() {
        List<RegionGroup> all = catalog.all();

        assertThat(all).hasSize(16);
        assertThat(all.get(0).sido()).isEqualTo("서울특별시");
        assertThat(all.get(15).sido()).isEqualTo("제주특별자치도");
    }

    @Test
    void 목록에_있는_지역은_유효하다() {
        assertThat(catalog.contains("대구광역시 북구")).isTrue();
        assertThat(catalog.contains("전남광주통합특별시 광산구")).isTrue();
        assertThat(catalog.contains("인천광역시 영종구")).isTrue();
        assertThat(catalog.contains("대구광역시 군위군")).isTrue();
    }

    @Test
    void 세종은_시군구_없이_유효하다() {
        assertThat(catalog.contains("세종특별자치시")).isTrue();
    }

    @Test
    void 목록에_없거나_형식이_다르면_무효다() {
        assertThat(catalog.contains("대구 북구")).isFalse();
        assertThat(catalog.contains("대구광역시")).isFalse();
        assertThat(catalog.contains("경기도 수원시 장안구")).isFalse();
        assertThat(catalog.contains("광주광역시 광산구")).isFalse();
        assertThat(catalog.contains("")).isFalse();
        assertThat(catalog.contains(null)).isFalse();
    }

    @Test
    void 모든_지역은_시도_이름으로_시작한다() {
        for (RegionGroup group : catalog.all()) {
            assertThat(group.regions()).isNotEmpty()
                    .allSatisfy(region -> assertThat(region).startsWith(group.sido()));
        }
    }
}
