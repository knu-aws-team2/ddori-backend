package com.knuawsteam2.backend.account;

/** 아이가 자기 이름과 지역을 확인하는 응답. 지역이 없는 옛 아이는 regionName 이 null 이다. */
public record ChildMeResponse(Long id, String name, String regionName) {

    public static ChildMeResponse from(Child child) {
        return new ChildMeResponse(child.getId(), child.getName(), child.getRegionName());
    }
}
