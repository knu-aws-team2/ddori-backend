package com.knuawsteam2.backend.shelter;

import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 아이 지역의 대피소 목록을 조회한다. 아이 위치는 받지 않는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChildShelterService {

    private final ChildRepository childRepository;
    private final ShelterRepository shelterRepository;

    public List<ShelterResponse> getShelters(Long childId) {
        Child child = childRepository.findById(childId)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));

        // 지역이 없던 시절에 만든 아이는 지역을 모르므로 빈 목록이다.
        if (child.getRegionName() == null) {
            return List.of();
        }

        return shelterRepository.findAllByRegionNameOrderByNameAsc(child.getRegionName()).stream()
                .map(ShelterResponse::from)
                .toList();
    }
}
