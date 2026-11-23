package com.knuawsteam2.backend.global.region;

import java.util.List;

/** 시도 하나와 그 아래 지역("시도 시군구") 목록. */
public record RegionGroup(String sido, List<String> regions) {
}
