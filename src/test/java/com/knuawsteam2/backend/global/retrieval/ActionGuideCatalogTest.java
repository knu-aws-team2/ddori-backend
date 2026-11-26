package com.knuawsteam2.backend.global.retrieval;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ActionGuideCatalogTest {

    private final ActionGuideCatalog catalog = new ActionGuideCatalog(ActionGuideLoader.loadFromClasspath());

    @Test
    void 파일_이름으로_제목과_출처를_찾는다() {
        ActionGuideCatalog.Source source = catalog.find("fire.md").orElseThrow();

        assertThat(source.title()).isEqualTo("화재 국민행동요령");
        assertThat(source.sourceUrl()).startsWith("https://www.safekorea.go.kr/");
    }

    @Test
    void 없는_파일_이름이나_null은_빈_값이다() {
        assertThat(catalog.find("없음.md")).isEmpty();
        assertThat(catalog.find(null)).isEmpty();
    }
}
