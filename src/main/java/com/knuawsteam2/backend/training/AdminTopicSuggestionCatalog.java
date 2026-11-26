package com.knuawsteam2.backend.training;

import com.knuawsteam2.backend.global.retrieval.ActionGuideCatalog;
import com.knuawsteam2.backend.global.retrieval.ActionGuideSection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 섹션별 레슨 추천 주제 카탈로그.
 *
 * <p>행동요령 원문 7개 파일은 제목 단계({@code ##}/{@code ###}/{@code ####})가 제각각이고,
 * 반복되는 "핵심/상세 행동요령"이나 성인·보호자 전용 절(운전, 물꼬, 노약자, 장애별 대응 등)이 섞여 있다.
 * 아이 훈련에 맞는 원문 소제목만 섹션별로 정리해 두고, 서버 기동 시 모든 항목이 실제
 * {@link ActionGuideCatalog} 원문에 존재하는지 검증해 원문과 어긋나지 않게 보장한다.
 */
@Component
public class AdminTopicSuggestionCatalog {

    private static final Pattern HEADING_LINE = Pattern.compile("^#{2,4}\\s+(.+)$");
    private static final Pattern NO_FORBIDDEN_CHARACTERS =
            Pattern.compile("^" + QuestionCandidateValidator.NO_FORBIDDEN_CHARACTERS_PATTERN + "$");
    /** DB topic 상한은 200자지만, 관리자가 추천 주제를 레슨 title(최대 100자)로 그대로 복사할 수 있게 100자로 제한한다. */
    private static final int MAX_TOPIC_LENGTH = 100;

    public record Entry(String topic, String sourceId, String sourceHeading) {}

    private final Map<String, List<Entry>> entriesBySectionCode;

    @Autowired
    public AdminTopicSuggestionCatalog(ActionGuideCatalog guideCatalog) {
        this(guideCatalog, defaultEntries());
    }

    AdminTopicSuggestionCatalog(ActionGuideCatalog guideCatalog, Map<String, List<Entry>> entriesBySectionCode) {
        if (entriesBySectionCode == null) {
            throw new IllegalStateException("추천 주제 카탈로그가 비어 있다.");
        }
        Map<String, Set<String>> headingsByFile = extractHeadings(guideCatalog);
        Map<String, List<Entry>> validated = new LinkedHashMap<>();
        for (Map.Entry<String, List<Entry>> section : entriesBySectionCode.entrySet()) {
            String sectionCode = section.getKey();
            List<Entry> rawEntries = section.getValue();
            if (sectionCode == null || sectionCode.isBlank() || rawEntries == null) {
                throw new IllegalStateException("추천 주제 섹션 정의가 비어 있다: section=" + sectionCode);
            }
            Set<String> seenTopics = new HashSet<>();
            Set<String> seenHeadings = new HashSet<>();
            for (Entry entry : rawEntries) {
                validateEntry(sectionCode, entry, headingsByFile, seenTopics, seenHeadings);
            }
            validated.put(sectionCode, List.copyOf(rawEntries));
        }
        this.entriesBySectionCode = Map.copyOf(validated);
    }

    public List<Entry> suggestionsFor(String sectionCode) {
        if (sectionCode == null) {
            return List.of();
        }
        return entriesBySectionCode.getOrDefault(sectionCode, List.of());
    }

    private static void validateEntry(
            String sectionCode,
            Entry entry,
            Map<String, Set<String>> headingsByFile,
            Set<String> seenTopics,
            Set<String> seenHeadings) {
        if (entry == null || entry.topic() == null || entry.topic().isBlank()
                || entry.sourceId() == null || entry.sourceId().isBlank()
                || entry.sourceHeading() == null || entry.sourceHeading().isBlank()) {
            throw new IllegalStateException("추천 주제 항목이 비어 있다: section=" + sectionCode);
        }
        if (entry.topic().codePointCount(0, entry.topic().length()) > MAX_TOPIC_LENGTH) {
            throw new IllegalStateException("추천 주제가 너무 길다: " + entry.topic());
        }
        if (!NO_FORBIDDEN_CHARACTERS.matcher(entry.topic()).matches()) {
            throw new IllegalStateException("추천 주제에 금지 문자가 있다: " + entry.topic());
        }
        Set<String> headings = headingsByFile.get(entry.sourceId());
        if (headings == null || !headings.contains(entry.sourceHeading())) {
            throw new IllegalStateException(
                    "추천 주제의 원문 소제목을 찾을 수 없다: sourceId=" + entry.sourceId()
                            + ", heading=" + entry.sourceHeading());
        }
        String normalizedTopic = QuestionCandidateValidator.normalizeForMatch(entry.topic());
        if (!seenTopics.add(normalizedTopic)) {
            throw new IllegalStateException("섹션에 중복된 추천 주제가 있다: section=" + sectionCode + ", topic=" + entry.topic());
        }
        String normalizedHeading = QuestionCandidateValidator.normalizeForMatch(entry.sourceHeading());
        if (!seenHeadings.add(normalizedHeading)) {
            throw new IllegalStateException(
                    "섹션에 중복된 원문 소제목이 있다: section=" + sectionCode + ", heading=" + entry.sourceHeading());
        }
    }

    private static Map<String, Set<String>> extractHeadings(ActionGuideCatalog guideCatalog) {
        Map<String, Set<String>> headingsByFile = new HashMap<>();
        for (ActionGuideSection section : guideCatalog.sections()) {
            Set<String> headings = headingsByFile.computeIfAbsent(section.fileName(), ignored -> new HashSet<>());
            if (section.heading() != null && !section.heading().isBlank()) {
                headings.add(section.heading().strip());
            }
            if (section.text() == null) {
                continue;
            }
            section.text().lines().forEach(line -> {
                Matcher matcher = HEADING_LINE.matcher(line);
                if (matcher.matches()) {
                    headings.add(matcher.group(1).strip());
                }
            });
        }
        return headingsByFile;
    }

    private static Map<String, List<Entry>> defaultEntries() {
        Map<String, List<Entry>> map = new LinkedHashMap<>();

        // 지진: 발생 시 대피 행동, 장소별 대피(운전·성인/보호자·장애별 및 본문 오기인 '집밖에 있을 경우' 제외), 대피 후, 아이가 함께할 수 있는 평소 대비
        map.put("EARTHQUAKE", List.of(
                new Entry("지진으로 흔들릴 때는?", "earthquake.md", "지진으로 흔들릴 때는?"),
                new Entry("지진 - 흔들림이 멈췄을 때는?", "earthquake.md", "흔들림이 멈췄을 때는?"),
                new Entry("지진 - 건물 밖으로 나갈 때는?", "earthquake.md", "건물 밖으로 나갈 때는?"),
                new Entry("지진 - 건물 밖으로 나왔을 때는?", "earthquake.md", "건물 밖으로 나왔을 때는?"),
                new Entry("지진 - 대피 장소를 찾을 때는?", "earthquake.md", "대피 장소를 찾을 때는?"),
                new Entry("지진 - 대피 장소에 도착한 후에는?", "earthquake.md", "대피 장소에 도착한 후에는?"),
                new Entry("지진 - 집안에 있을 경우", "earthquake.md", "집안에 있을 경우"),
                new Entry("지진 - 엘리베이터에 있을 경우", "earthquake.md", "엘리베이터에 있을 경우"),
                new Entry("지진 - 학교에 있을 경우", "earthquake.md", "학교에 있을 경우"),
                new Entry("지진 - 백화점, 마트에 있을 경우", "earthquake.md", "백화점, 마트에 있을 경우"),
                new Entry("지진 - 극장, 경기장에 있을 경우", "earthquake.md", "극장\u2027경기장에 있을 경우"),
                new Entry("지진 - 전철을 타고 있을 경우", "earthquake.md", "전철을 타고 있을 경우"),
                new Entry("지진 - 산이나 바다에 있을 경우", "earthquake.md", "산이나 바다에 있을 경우"),
                new Entry("지진 - 흔들림이 멈추거나 대피 후에는 이렇게 행동합니다.", "earthquake.md", "흔들림이 멈추거나 대피 후에는 이렇게 행동합니다."),
                new Entry("지진 - 집 안에서의 안전을 확보합니다.", "earthquake.md", "집 안에서의 안전을 확보합니다."),
                new Entry("지진 - 평상시 가족회의를 통하여 위급한 상황에 대비합니다.", "earthquake.md", "평상시 가족회의를 통하여 위급한 상황에 대비합니다."),
                new Entry("지진 - 평소 비상용품을 잘 준비해 둡니다.", "earthquake.md", "평소 비상용품을 잘 준비해 둡니다.")));

        // 비와 물: 호우·홍수·태풍·산사태. 반복되는 핵심/상세 행동요령, 파일 간 중복, 성인용(물꼬·노약자·차량 침수), Q & A 제외
        map.put("WATER", List.of(
                new Entry("호우특보 예보시", "heavy-rain.md", "호우특보 예보시"),
                new Entry("호우특보 중", "heavy-rain.md", "호우특보 중"),
                new Entry("호우 이후", "heavy-rain.md", "호우 이후"),
                new Entry("호우 - 낙뢰", "heavy-rain.md", "낙뢰"),
                new Entry("호우 - 어린이 행동요령", "heavy-rain.md", "어린이"),
                new Entry("홍수 예보와 경보 시 행동요령", "flood.md", "홍수 예\u00B7경보 시 행동요령"),
                new Entry("태풍 예보시", "typhoon.md", "태풍 예보시"),
                new Entry("태풍 특보 중", "typhoon.md", "태풍 특보 중"),
                new Entry("태풍 이후", "typhoon.md", "태풍 이후"),
                new Entry("태풍 - 강풍에 의한 낙하물", "typhoon.md", "강풍에 의한 낙하물"),
                new Entry("산사태 평소 대비", "landslide.md", "산사태 평소 대비"),
                new Entry("산사태 발생 우려 시", "landslide.md", "산사태 발생 우려 시"),
                new Entry("산사태 발생 시", "landslide.md", "산사태 발생 시"),
                new Entry("산사태 발생 후", "landslide.md", "산사태 발생 후")));

        // 불: fire.md는 #### 5개가 모두 아이·생활 안전에 적합하다. 원문 오기('화재가 울릴 때')는 표시 topic만 다듬는다.
        map.put("FIRE", List.of(
                new Entry("화재경보가 울릴 때", "fire.md", "화재가 울릴 때"),
                new Entry("화재 - 불을 발견했을 때", "fire.md", "불을 발견했을 때"),
                new Entry("화재 - 소화기 사용법", "fire.md", "소화기 사용법"),
                new Entry("화재 - 옷에 불이 붙었을 때", "fire.md", "옷에 불이 붙었을 때"),
                new Entry("아파트(공동주택) 화재 발생 시", "fire.md", "아파트(공동주택) 화재 발생 시")));

        // 더위: 반복되는 핵심/상세 행동요령 대신 내용 단위 제목 4개
        map.put("HEAT", List.of(
                new Entry("폭염 - 평상시 행동요령", "heat-wave.md", "평상시 행동요령"),
                new Entry("폭염 발생 시 행동요령", "heat-wave.md", "폭염발생 시 행동요령"),
                new Entry("폭염 특보", "heat-wave.md", "폭염 특보"),
                new Entry("폭염 - 더위 질병상식", "heat-wave.md", "더위 질병상식")));

        return map;
    }
}
