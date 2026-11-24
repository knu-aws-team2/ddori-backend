package com.knuawsteam2.backend.alert;

import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.ChildRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 재알림 대상 아이를 정하고 저장한다. */
@Service
@RequiredArgsConstructor
public class AlertReminderService {

    private final ChildRepository childRepository;
    private final AlertReminderRepository alertReminderRepository;

    /**
     * 알림 지역에 해당하는 아이마다 대상 줄을 만든다. 알림을 저장하는 트랜잭션 안에서 부른다.
     *
     * @return 만든 줄 수
     */
    @Transactional
    public int createTargets(DisasterAlert alert) {
        List<AlertReminder> targets = childRepository.findAllByRegionNameIsNotNull().stream()
                .filter(child -> RegionMatcher.matches(alert.getRegionName(), child.getRegionName()))
                .map(child -> new AlertReminder(alert, child))
                .toList();
        alertReminderRepository.saveAll(targets);
        return targets.size();
    }
}
