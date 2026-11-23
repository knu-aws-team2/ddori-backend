package com.knuawsteam2.backend.account;

/**
 * 아이 목록의 한 항목. 연결 코드는 등록하거나 다시 발급할 때만 보여 주고 목록에는 넣지 않는다.
 * 지역이 없던 시절에 만든 아이는 regionName 이 null 이다.
 */
public record ChildResponse(Long id, String name, String regionName) {

    public static ChildResponse from(Child child) {
        return new ChildResponse(child.getId(), child.getName(), child.getRegionName());
    }
}
