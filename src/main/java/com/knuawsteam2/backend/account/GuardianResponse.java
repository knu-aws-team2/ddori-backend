package com.knuawsteam2.backend.account;

public record GuardianResponse(Long id, String loginId, String name) {

    public static GuardianResponse from(Guardian guardian) {
        return new GuardianResponse(guardian.getId(), guardian.getLoginId(), guardian.getName());
    }
}
