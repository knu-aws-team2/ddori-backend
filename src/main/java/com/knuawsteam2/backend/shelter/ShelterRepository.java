package com.knuawsteam2.backend.shelter;

import java.util.List;
import org.springframework.data.repository.Repository;

/**
 * 대피소 조회. 대피소는 Flyway 초기 데이터로만 바뀌므로 저장·삭제 메서드가 없는 Repository를 상속한다.
 */
public interface ShelterRepository extends Repository<Shelter, Long> {

    // → WHERE region_name = ? ORDER BY name. idx_shelter_region_name_name 인덱스를 쓴다.
    List<Shelter> findAllByRegionNameOrderByNameAsc(String regionName);
}
