package com.knuawsteam2.backend.shelter;

/**
 * 아이에게 주는 대피소 한 곳. 거리 계산과 가까운 순 정렬은 프론트엔드가 기기 안에서 한다.
 */
public record ShelterResponse(
        Long id,
        String name,
        String address,
        double latitude,
        double longitude,
        String type) {

    static ShelterResponse from(Shelter shelter) {
        return new ShelterResponse(
                shelter.getId(),
                shelter.getName(),
                shelter.getAddress(),
                shelter.getLatitude(),
                shelter.getLongitude(),
                shelter.getType());
    }
}
