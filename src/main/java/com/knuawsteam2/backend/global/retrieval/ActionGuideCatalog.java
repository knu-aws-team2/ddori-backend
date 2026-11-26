package com.knuawsteam2.backend.global.retrieval;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** 행동요령 원문 조각과, 파일 이름으로 찾는 출처(제목, 주소) 목록. */
public class ActionGuideCatalog {

    public record Source(String title, String sourceUrl) {}

    private final List<ActionGuideSection> sections;
    private final Map<String, Source> sources = new LinkedHashMap<>();

    public ActionGuideCatalog(List<ActionGuideSection> sections) {
        this.sections = List.copyOf(sections);
        for (ActionGuideSection s : this.sections) {
            sources.putIfAbsent(s.fileName(), new Source(s.title(), s.sourceUrl()));
        }
    }

    public List<ActionGuideSection> sections() {
        return sections;
    }

    public Optional<Source> find(String fileName) {
        return fileName == null ? Optional.empty() : Optional.ofNullable(sources.get(fileName));
    }
}
