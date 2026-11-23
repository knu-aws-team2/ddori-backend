package com.knuawsteam2.backend.global.region;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** 선택할 수 있는 지역 목록. 시작할 때 classpath:regions.json 을 한 번 읽는다. */
@Component
public class RegionCatalog {

    private final List<RegionGroup> groups;
    private final Set<String> regionNames;

    public RegionCatalog(JsonMapper jsonMapper) {
        try (InputStream in = new ClassPathResource("regions.json").getInputStream()) {
            this.groups = List.copyOf(jsonMapper.readValue(in, new TypeReference<List<RegionGroup>>() { }));
        } catch (IOException e) {
            throw new UncheckedIOException("regions.json 을 읽지 못했다.", e);
        }
        Set<String> names = new HashSet<>();
        groups.forEach(group -> names.addAll(group.regions()));
        this.regionNames = Set.copyOf(names);
    }

    public List<RegionGroup> all() {
        return groups;
    }

    /** 목록에 있는 지역 이름과 정확히 일치할 때만 true. null 은 false. */
    public boolean contains(String regionName) {
        return regionName != null && regionNames.contains(regionName);
    }
}
