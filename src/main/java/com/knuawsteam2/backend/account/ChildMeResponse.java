package com.knuawsteam2.backend.account;

import com.knuawsteam2.backend.training.TrainingLevel;

/** 아이가 자기 이름, 지역, 누적 포인트와 레벨을 확인하는 응답. 지역이 없는 옛 아이는 regionName 이 null 이다. */
public record ChildMeResponse(
        Long id, String name, String regionName, int totalPoints, int level, String levelTitle) {

    public static ChildMeResponse of(Child child, int totalPoints, TrainingLevel trainingLevel) {
        return new ChildMeResponse(
                child.getId(),
                child.getName(),
                child.getRegionName(),
                totalPoints,
                trainingLevel.level(),
                trainingLevel.title());
    }
}
