package com.knuawsteam2.backend.account;

import java.time.Instant;

/**
 * 아이를 등록한 직후의 응답. 보호자가 아이 기기에 입력할 연결 코드를 함께 돌려준다.
 */
public record ChildCreateResponse(Long id, String name, String regionName, String linkCode, Instant linkCodeExpiresAt) {

    public static ChildCreateResponse from(Child child) {
        return new ChildCreateResponse(child.getId(), child.getName(), child.getRegionName(),
                child.getLinkCode(), child.getLinkCodeExpiresAt());
    }
}
