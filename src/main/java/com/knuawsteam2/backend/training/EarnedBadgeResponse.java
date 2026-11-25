package com.knuawsteam2.backend.training;

public record EarnedBadgeResponse(Long id, String code, String name, Long sectionId) {

    public static EarnedBadgeResponse from(Badge badge) {
        Long sectionId = badge.getSection() != null ? badge.getSection().getId() : null;
        return new EarnedBadgeResponse(badge.getId(), badge.getCode(), badge.getName(), sectionId);
    }
}
