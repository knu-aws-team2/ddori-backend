package com.knuawsteam2.backend.shelter;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/**
 * 지진 옥외대피소 한 곳. Flyway 초기 데이터(R__seed_shelters.sql)로만 들어가고 앱에서는 읽기만 한다.
 * 위경도는 WGS84 십진 도다. regionName 은 아이 지역(Child.regionName)과 같은 형식이다. (예: 대구광역시 북구)
 */
@Entity
@Immutable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Shelter {

    @Id
    private Long id;

    private String name;

    private String address;

    private double latitude;

    private double longitude;

    // 원본 데이터의 유형. 예: 운동장, 공원
    private String type;

    private String regionName;
}
