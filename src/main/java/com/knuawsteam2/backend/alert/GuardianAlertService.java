package com.knuawsteam2.backend.alert;

import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.account.GuardianRepository;
import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;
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
public class GuardianAlertService {

    private final GuardianRepository guardianRepository;
    private final ChildRepository childRepository;
    private final DisasterAlertRepository disasterAlertRepository;
    private final AlertReplyRepository alertReplyRepository;

    /**
     * 최근 7일 안에 온 알림 중 내 아이 지역에 해당하는 것을 최신순으로 최대 20건, 알림마다 지역이 맞는 내 아이들의 응답과 함께 돌려준다.
     */
    public List<GuardianAlertResponse> getAlerts(Long guardianId) {
        if (!guardianRepository.existsById(guardianId)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        List<Child> children = childRepository.findAllByGuardianIdOrderByIdAsc(guardianId).stream()
                .filter(child -> child.getRegionName() != null)
                .toList();
        if (children.isEmpty()) {
            return List.of();
        }

        Instant since = Instant.now().minus(ChildAlertService.RECENT_PERIOD);
        List<DisasterAlert> alerts =
                disasterAlertRepository.findAllByIssuedAtGreaterThanEqualOrderByIssuedAtDescIdDesc(since).stream()
                        .filter(alert -> children.stream()
                                .anyMatch(child -> RegionMatcher.matches(alert.getRegionName(), child.getRegionName())))
                        .limit(ChildAlertService.MAX_ALERTS)
                        .toList();
        if (alerts.isEmpty()) {
            return List.of();
        }

        Map<String, AlertReplyResponse> replies = new HashMap<>();
        alertReplyRepository
                .findAllByAlertIdInAndChildIdIn(
                        alerts.stream().map(DisasterAlert::getId).toList(),
                        children.stream().map(Child::getId).toList())
                .forEach(reply -> replies.put(key(reply.getAlert().getId(), reply.getChild().getId()),
                        AlertReplyResponse.from(reply)));

        return alerts.stream()
                .map(alert -> new GuardianAlertResponse(
                        alert.getId(),
                        alert.getDisasterType(),
                        alert.getEmergencyStep(),
                        alert.getIssuedAt(),
                        alert.getMessage(),
                        children.stream()
                                .filter(child -> RegionMatcher.matches(alert.getRegionName(), child.getRegionName()))
                                .map(child -> new GuardianAlertResponse.ChildReply(
                                        child.getId(), child.getName(),
                                        replies.get(key(alert.getId(), child.getId()))))
                                .toList()))
                .toList();
    }

    private static String key(Long alertId, Long childId) {
        return alertId + ":" + childId;
    }
}
