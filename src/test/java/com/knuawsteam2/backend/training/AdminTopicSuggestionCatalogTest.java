package com.knuawsteam2.backend.training;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.knuawsteam2.backend.global.retrieval.ActionGuideCatalog;
import com.knuawsteam2.backend.global.retrieval.ActionGuideLoader;
import com.knuawsteam2.backend.global.retrieval.ActionGuideSection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class AdminTopicSuggestionCatalogTest {

    private static final Pattern NO_FORBIDDEN =
            Pattern.compile("^" + QuestionCandidateValidator.NO_FORBIDDEN_CHARACTERS_PATTERN + "$");

    private final ActionGuideCatalog realGuideCatalog =
            new ActionGuideCatalog(ActionGuideLoader.loadFromClasspath());

    @Test
    void 실제_행동요령_원문과_모든_추천_주제가_일치한다() {
        AdminTopicSuggestionCatalog catalog = new AdminTopicSuggestionCatalog(realGuideCatalog);

        assertThat(catalog.suggestionsFor("EARTHQUAKE"))
                .isNotEmpty()
                .extracting(AdminTopicSuggestionCatalog.Entry::sourceId)
                .containsOnly("earthquake.md");
        assertThat(catalog.suggestionsFor("WATER"))
                .isNotEmpty()
                .extracting(AdminTopicSuggestionCatalog.Entry::sourceId)
                .containsOnly("heavy-rain.md", "flood.md", "typhoon.md", "landslide.md");
        assertThat(catalog.suggestionsFor("FIRE"))
                .isNotEmpty()
                .extracting(AdminTopicSuggestionCatalog.Entry::sourceId)
                .containsOnly("fire.md");
        assertThat(catalog.suggestionsFor("HEAT"))
                .isNotEmpty()
                .extracting(AdminTopicSuggestionCatalog.Entry::sourceId)
                .containsOnly("heat-wave.md");
    }

    @Test
    void 모든_추천_주제는_금지_문자가_없고_아이용_제외_절을_포함하지_않는다() {
        AdminTopicSuggestionCatalog catalog = new AdminTopicSuggestionCatalog(realGuideCatalog);

        for (String code : List.of("EARTHQUAKE", "WATER", "FIRE", "HEAT")) {
            for (AdminTopicSuggestionCatalog.Entry entry : catalog.suggestionsFor(code)) {
                assertThat(entry.topic()).as(entry.topic()).matches(NO_FORBIDDEN);
                assertThat(entry.topic().codePointCount(0, entry.topic().length())).isLessThanOrEqualTo(100);
            }
        }
        assertThat(catalog.suggestionsFor("EARTHQUAKE"))
                .extracting(AdminTopicSuggestionCatalog.Entry::sourceHeading)
                .doesNotContain(
                        "집밖에 있을 경우",
                        "운전을 하고 있는 경우",
                        "시력이 좋지 않거나 시각장애가 있는 경우",
                        "유아차 보다는 아기띠를 사용합니다.");
        assertThat(catalog.suggestionsFor("WATER"))
                .extracting(AdminTopicSuggestionCatalog.Entry::sourceHeading)
                .doesNotContain("물꼬", "노약자", "차량 침수", "Q & A");
        assertThat(catalog.suggestionsFor("FIRE"))
                .extracting(AdminTopicSuggestionCatalog.Entry::topic)
                .contains("화재경보가 울릴 때")
                .doesNotContain("화재가 울릴 때");
    }

    @Test
    void 없는_섹션_코드는_빈_목록을_돌려준다() {
        AdminTopicSuggestionCatalog catalog = new AdminTopicSuggestionCatalog(realGuideCatalog);

        assertThat(catalog.suggestionsFor("UNKNOWN")).isEmpty();
        assertThat(catalog.suggestionsFor(null)).isEmpty();
    }

    @Test
    void 원문에_없는_소제목이나_파일이면_기동_검증에서_실패한다() {
        ActionGuideCatalog minimal = new ActionGuideCatalog(List.of(
                new ActionGuideSection("earthquake.md", "지진", "https://eq", "지진 발생 시",
                        "## 지진 발생 시\n#### 학교에 있을 경우\n- 책상 아래로 들어가요.")));

        assertThatThrownBy(() -> new AdminTopicSuggestionCatalog(minimal, Map.of(
                "EARTHQUAKE", List.of(new AdminTopicSuggestionCatalog.Entry("지진 - 없는 주제", "earthquake.md", "없는 주제")))))
                .isInstanceOf(IllegalStateException.class);

        assertThatThrownBy(() -> new AdminTopicSuggestionCatalog(minimal, Map.of(
                "EARTHQUAKE", List.of(new AdminTopicSuggestionCatalog.Entry("지진 - 학교", "unknown.md", "학교에 있을 경우")))))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void 금지_문자나_중복_또는_비어있는_항목은_기동_검증에서_실패한다() {
        ActionGuideCatalog minimal = new ActionGuideCatalog(List.of(
                new ActionGuideSection("earthquake.md", "지진", "https://eq", "지진 발생 시",
                        "## 지진 발생 시\n#### 학교에 있을 경우\n- 책상 아래로 들어가요.\n#### 집에 있을 경우\n- 탁자 아래로 들어가요.")));

        assertThatThrownBy(() -> new AdminTopicSuggestionCatalog(minimal, Map.of(
                "EARTHQUAKE", List.of(new AdminTopicSuggestionCatalog.Entry("지진\u00B7학교", "earthquake.md", "학교에 있을 경우")))))
                .isInstanceOf(IllegalStateException.class);

        assertThatThrownBy(() -> new AdminTopicSuggestionCatalog(minimal, Map.of(
                "EARTHQUAKE", List.of(
                        new AdminTopicSuggestionCatalog.Entry("지진 - 학교에 있을 경우", "earthquake.md", "학교에 있을 경우"),
                        new AdminTopicSuggestionCatalog.Entry("지진 - 학교에있을경우", "earthquake.md", "집에 있을 경우")))))
                .isInstanceOf(IllegalStateException.class);

        assertThatThrownBy(() -> new AdminTopicSuggestionCatalog(minimal, Map.of(
                "EARTHQUAKE", List.of(
                        new AdminTopicSuggestionCatalog.Entry("지진 - 학교에서", "earthquake.md", "학교에 있을 경우"),
                        new AdminTopicSuggestionCatalog.Entry("지진 - 학교 대피", "earthquake.md", "학교에 있을 경우")))))
                .isInstanceOf(IllegalStateException.class);

        assertThatThrownBy(() -> new AdminTopicSuggestionCatalog(minimal, Map.of(
                "EARTHQUAKE", Collections.singletonList(null))))
                .isInstanceOf(IllegalStateException.class);
    }
}
