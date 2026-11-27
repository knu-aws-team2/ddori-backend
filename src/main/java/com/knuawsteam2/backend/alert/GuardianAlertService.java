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
    private final AlertReminderRepository alertReminderRepository;

    /**
     * 최근 7일 안에 아이 등록 이후로 발송된 알림 중 내 아이 지역에 해당하는 것을 최신순으로 최대 20건,
     * 알림마다 대상이 되는 내 아이들의 응답과 함께 돌려준다.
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

        Instant recentSince = Instant.now().minus(ChildAlertService.RECENT_PERIOD);
        Instant earliestSince = children.stream()
                .map(child -> ChildAlertService.receivedSince(child, recentSince))
                .min(Instant::compareTo)
                .orElse(recentSince);
        List<DisasterAlert> alerts =
                disasterAlertRepository.findAllByIssuedAtGreaterThanEqualOrderByIssuedAtDescIdDesc(earliestSince).stream()
                        .filter(alert -> children.stream()
                                .anyMatch(child -> ChildAlertService.isReceivedBy(alert, child, recentSince)))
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

        Map<String, AlertReminder> reminders = new HashMap<>();
        alertReminderRepository
                .findAllByAlertIdInAndChildIdIn(
                        alerts.stream().map(DisasterAlert::getId).toList(),
                        children.stream().map(Child::getId).toList())
                .forEach(reminder -> reminders.put(key(reminder.getAlert().getId(), reminder.getChild().getId()),
                        reminder));

        return alerts.stream()
                .map(alert -> new GuardianAlertResponse(
                        alert.getId(),
                        alert.getDisasterType(),
                        alert.getEmergencyStep(),
                        alert.getIssuedAt(),
                        alert.getMessage(),
                        children.stream()
                                .filter(child -> ChildAlertService.isReceivedBy(alert, child, recentSince))
                                .map(child -> childReply(
                                        child, replies.get(key(alert.getId(), child.getId())),
                                        reminders.get(key(alert.getId(), child.getId()))))
                                .toList()))
                .toList();
    }

    private static GuardianAlertResponse.ChildReply childReply(
            Child child, AlertReplyResponse reply, AlertReminder reminder) {
        return new GuardianAlertResponse.ChildReply(
                child.getId(), child.getName(), reply,
                reminder == null ? 0 : reminder.getRemindCount(),
                reminder == null ? null : reminder.getNoResponseAt(),
                reminder == null ? null : reminder.getLastRemindedAt());
    }

    private static String key(Long alertId, Long childId) {
        return alertId + ":" + childId;
    }
}
