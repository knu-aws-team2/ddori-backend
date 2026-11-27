package com.knuawsteam2.backend.alert;

import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.ChildRepository;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 재알림 대상 아이를 정하고 저장하고, 회차마다 응답 없는 아이를 처리한다. */
@Service
@RequiredArgsConstructor
public class AlertReminderService {

    private final ChildRepository childRepository;
    private final AlertReminderRepository alertReminderRepository;
    private final AlertReplyRepository alertReplyRepository;
    private final ReminderProperties properties;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 알림 지역에 해당하고 알림 발송 시각 이전에 등록된 아이마다 대상 줄을 만든다. 알림을 저장하는 트랜잭션 안에서 부른다.
     *
     * @return 만든 줄 수
     */
    @Transactional
    public int createTargets(DisasterAlert alert) {
        List<AlertReminder> targets = childRepository.findAllByRegionNameIsNotNull().stream()
                .filter(child -> RegionMatcher.matches(alert.getRegionName(), child.getRegionName()))
                .filter(child -> ChildAlertService.isIssuedOnOrAfterRegistration(alert, child))
                .map(child -> new AlertReminder(alert, child))
                .toList();
        alertReminderRepository.saveAll(targets);
        return targets.size();
    }

    /**
     * round 회차 재알림을 처리한다. 아직 응답하지 않았고 이 회차를 처리하지 않은 아이만 올리고, 올린 아이마다 이벤트를 낸다.
     * 같은 회차가 다시 오거나 낮은 회차가 늦게 와도 한 번만 처리된다.
     *
     * @return 처리한 아이 수
     */
    @Transactional
    public int fire(Long alertId, int round, Instant now) {
        int max = properties.maxCount();
        if (round < 1 || round > max) {
            return 0;
        }
        // 줄을 먼저 잠가 같은 알림의 fire 를 직렬화한다. 아래 조회는 이미 잠근 같은 엔티티에 아이와 보호자를 붙인다.
        if (alertReminderRepository.findAllForUpdateByAlertId(alertId).isEmpty()) {
            return 0;
        }
        List<AlertReminder> targets = alertReminderRepository.findAllWithGuardianByAlertId(alertId);
        List<Long> childIds = targets.stream().map(target -> target.getChild().getId()).toList();
        Set<Long> repliedChildIds = alertReplyRepository.findAllByAlertIdInAndChildIdIn(List.of(alertId), childIds)
                .stream()
                .map(reply -> reply.getChild().getId())
                .collect(Collectors.toSet());
        int updated = 0;
        for (AlertReminder target : targets) {
            Child child = target.getChild();
            if (repliedChildIds.contains(child.getId()) || !target.remind(round, now)) {
                continue;
            }
            eventPublisher.publishEvent(new AlertRemindedEvent(
                    alertId, child.getId(), child.getGuardian().getId(), round, max, now, round == max));
            updated++;
        }
        return updated;
    }
}
