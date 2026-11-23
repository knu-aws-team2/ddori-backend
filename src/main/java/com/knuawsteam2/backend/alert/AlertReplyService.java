package com.knuawsteam2.backend.alert;

import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AlertReplyService {

    private final ChildRepository childRepository;
    private final ChildAlertService childAlertService;
    private final AlertReplyRepository alertReplyRepository;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 아이 행을 먼저 잠가서 같은 아이의 응답을 차례로 처리한다. 연타해도 (아이, 알림) 한 줄만 남는다.
     * 처음 응답했거나 값이 바뀐 경우에만 이벤트를 발행한다. 위치만 바뀌면 statusChanged 가 false 다.
     */
    @Transactional
    public AlertReplyResponse reply(Long childId, Long alertId, AlertReplyRequest request) {
        Child child = childRepository.findForUpdateById(childId)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
        if (request.status() == ReplyStatus.SAFE && request.location() != null) {
            throw new LocationNotAllowedException();
        }
        DisasterAlert alert = childAlertService.findReceivedAlert(child, alertId);
        // PostgreSQL TIMESTAMPTZ 는 마이크로초까지라 응답 시각을 같은 정밀도로 맞춘다.
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);

        AlertReply reply = alertReplyRepository.findByChildIdAndAlertId(childId, alertId).orElse(null);
        ReplyChange change;
        if (reply == null) {
            reply = alertReplyRepository.save(new AlertReply(child, alert, request.status(), request.location(), now));
            change = ReplyChange.STATUS_CHANGED;
        } else {
            change = reply.change(request.status(), request.location(), now);
        }
        if (change != ReplyChange.UNCHANGED) {
            eventPublisher.publishEvent(new AlertReplySavedEvent(
                    alertId, childId, reply.getStatus(), change == ReplyChange.STATUS_CHANGED));
        }
        return AlertReplyResponse.from(reply);
    }
}
