package com.knuawsteam2.backend.alert;

import java.util.Optional;
import org.springframework.data.repository.Repository;

/**
 * 재난 종류 → 행동 카드 묶음 대응표 조회. 읽기만 한다.
 */
public interface ActionCardGroupDisasterTypeRepository extends Repository<ActionCardGroupDisasterType, String> {

    // 기본 키(재난 종류)로 한 줄을 찾는다. 대응표에 없는 재난 종류(예: 기타)면 비어 있다.
    Optional<ActionCardGroupDisasterType> findById(String disasterType);
}
