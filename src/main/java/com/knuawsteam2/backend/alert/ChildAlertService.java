package com.knuawsteam2.backend.alert;

import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChildAlertService {

    static final Duration RECENT_PERIOD = Duration.ofDays(7);
    static final int MAX_ALERTS = 20;

    private final ChildRepository childRepository;
    private final DisasterAlertRepository disasterAlertRepository;
    private final AlertReplyRepository alertReplyRepository;
    private final AlertReminderRepository alertReminderRepository;
    private final ActionCardService actionCardService;

    /** 최근 7일 안에 아이 등록 이후로 발송된 알림 중 아이 지역에 해당하는 것을 최신순으로 최대 20건 돌려준다. */
    public List<ChildAlertResponse> getAlerts(Long childId) {
        Child child = findChild(childId);
        String regionName = child.getRegionName();
        if (regionName == null) {
            return List.of();
        }
        Instant since = receivedSince(child, recentSince());
        List<DisasterAlert> alerts =
                disasterAlertRepository.findAllByIssuedAtGreaterThanEqualOrderByIssuedAtDescIdDesc(since).stream()
                        .filter(alert -> RegionMatcher.matches(alert.getRegionName(), regionName))
                        .limit(MAX_ALERTS)
                        .toList();
        if (alerts.isEmpty()) {
            return List.of();
        }
        Map<Long, AlertReminder> reminders = new HashMap<>();
        alertReminderRepository
                .findAllByAlertIdInAndChildIdIn(alerts.stream().map(DisasterAlert::getId).toList(), List.of(childId))
                .forEach(reminder -> reminders.put(reminder.getAlert().getId(), reminder));
        return alerts.stream()
                .map(alert -> ChildAlertResponse.from(alert, reminders.get(alert.getId())))
                .toList();
    }

    /** 최근 7일 안에 아이 등록 이후로 발송된 아이 지역 알림 한 건을 이 아이가 남긴 응답, 행동 카드와 함께 돌려준다. */
    public ChildAlertDetailResponse getAlert(Long childId, Long alertId) {
        DisasterAlert alert = findReceivedAlert(findChild(childId), alertId);
        AlertReplyResponse myReply = alertReplyRepository.findByChildIdAndAlertId(childId, alertId)
                .map(AlertReplyResponse::from)
                .orElse(null);
        AlertReminder reminder = alertReminderRepository.findByAlertIdAndChildId(alertId, childId)
                .orElse(null);
        List<ActionCardResponse> actionCards = actionCardService.getCards(alert.getDisasterType());
        return new ChildAlertDetailResponse(ChildAlertResponse.from(alert, reminder), myReply, actionCards);
    }

    /** 음성으로 읽어 줄 문장. 판정은 단건 조회와 같고, 알림 응답의 쉬운 말 자리와 같은 문장이다. */
    public String getSpokenText(Long childId, Long alertId) {
        return ChildAlertResponse.spokenText(findReceivedAlert(findChild(childId), alertId));
    }

    /**
     * 단건 조회, 음성 안내, 응답 저장이 같이 쓰는 판정이다. 목록과 같은 최근 7일 안에 아이 등록 이후로 발송된 내 지역 알림만 찾는다.
     * 없는 알림, 내 지역이 아닌 알림, 7일이 지난 알림, 아이 등록 이전에 발송된 알림, 지역이 없는 아이는 모두 AlertNotFoundException 이다.
     */
    DisasterAlert findReceivedAlert(Child child, Long alertId) {
        if (child.getRegionName() == null) {
            throw new AlertNotFoundException();
        }
        Instant recentSince = recentSince();
        return disasterAlertRepository.findById(alertId)
                .filter(alert -> isReceivedBy(alert, child, recentSince))
                .orElseThrow(AlertNotFoundException::new);
    }

    /** 아이가 받을 수 있는 알림의 가장 이른 발송 시각. 최근 7일과 아이 등록 시각 중 더 늦은 쪽이다. */
    static Instant receivedSince(Child child, Instant recentSince) {
        Instant createdAt = child.getCreatedAt();
        if (createdAt == null || createdAt.isBefore(recentSince)) {
            return recentSince;
        }
        return createdAt;
    }

    /** 알림 발송 시각이 아이 등록 시각보다 빠르지 않으면 true. 정확히 같은 시각은 포함한다. */
    static boolean isIssuedOnOrAfterRegistration(DisasterAlert alert, Child child) {
        Instant createdAt = child.getCreatedAt();
        return createdAt == null || !alert.getIssuedAt().isBefore(createdAt);
    }

    /** 최근 7일, 아이 등록 시각, 지역 조건을 모두 만족해 이 아이가 받은 알림인지 판정한다. */
    static boolean isReceivedBy(DisasterAlert alert, Child child, Instant recentSince) {
        String regionName = child.getRegionName();
        if (regionName == null) {
            return false;
        }
        return !alert.getIssuedAt().isBefore(receivedSince(child, recentSince))
                && RegionMatcher.matches(alert.getRegionName(), regionName);
    }

    /** 목록과 단건이 같은 기준을 쓴다. 정확히 7일 전 알림은 포함한다. */
    private Instant recentSince() {
        return Instant.now().minus(RECENT_PERIOD);
    }

    /** 토큰의 아이 계정이 아직 있는지만 확인한다. 없으면 401. */
    public void requireChild(Long childId) {
        findChild(childId);
    }

    private Child findChild(Long childId) {
        return childRepository.findById(childId)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
    }
}
