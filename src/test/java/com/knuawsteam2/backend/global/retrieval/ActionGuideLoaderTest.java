package com.knuawsteam2.backend.global.retrieval;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class ActionGuideLoaderTest {

    @Test
    void classpath에서_README를_뺀_7개_파일을_읽어_24조각으로_나눈다() {
        List<ActionGuideSection> s = ActionGuideLoader.loadFromClasspath();

        assertThat(s).extracting(ActionGuideSection::fileName)
                .doesNotContain("README.md")
                .containsOnly("earthquake.md", "fire.md", "flood.md", "heat-wave.md",
                        "heavy-rain.md", "landslide.md", "typhoon.md");
        assertThat(s).hasSize(24);
    }

    @Test
    void 두번째_수준_제목이_없는_fire는_네번째_수준_제목으로_5조각이다() {
        List<ActionGuideSection> fire = ActionGuideLoader.loadFromClasspath().stream()
                .filter(x -> x.fileName().equals("fire.md")).toList();

        assertThat(fire).extracting(ActionGuideSection::heading).containsExactly(
                "화재가 울릴 때", "불을 발견했을 때", "소화기 사용법",
                "옷에 불이 붙었을 때", "아파트(공동주택) 화재 발생 시");
    }

    @Test
    void 조각_본문에_머리와_출처_인용이_없다() {
        for (ActionGuideSection s : ActionGuideLoader.loadFromClasspath()) {
            assertThat(s.text()).as(s.fileName() + " " + s.heading())
                    .doesNotContain("http", "source_url", "retrieved_at", "소관부서");
            // 표 구분선(|---|)은 원문이라 남을 수 있다. 머리 구분선(---만 있는 줄)만 없어야 한다.
            assertThat(s.text().lines().map(String::trim)).as(s.fileName() + " " + s.heading()).doesNotContain("---");
        }
    }

    @Test
    void 모든_조각에_파일_title과_safekorea_출처가_있다() {
        for (ActionGuideSection s : ActionGuideLoader.loadFromClasspath()) {
            assertThat(s.title()).as(s.fileName()).isNotBlank();
            assertThat(s.sourceUrl()).as(s.fileName()).startsWith("https://www.safekorea.go.kr/");
        }
    }

    @Test
    void 머리가_없는_원문은_title과_url이_null이다() {
        List<ActionGuideSection> s = ActionGuideLoader.parse("x.md", "## 가\n본문\n");

        assertThat(s).hasSize(1);
        assertThat(s.get(0).title()).isNull();
        assertThat(s.get(0).sourceUrl()).isNull();
        assertThat(s.get(0).heading()).isEqualTo("가");
    }

    @Test
    void 내용이_빈_조각은_버린다() {
        List<ActionGuideSection> s = ActionGuideLoader.parse("x.md", "## 가\n\n## 나\n본문\n");

        assertThat(s).extracting(ActionGuideSection::heading).containsExactly("나");
    }
}
