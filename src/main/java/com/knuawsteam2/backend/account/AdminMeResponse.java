package com.knuawsteam2.backend.account;

public record AdminMeResponse(Long id, String loginId) {

    public static AdminMeResponse from(Admin admin) {
        return new AdminMeResponse(admin.getId(), admin.getLoginId());
    }
}
