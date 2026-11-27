package com.knuawsteam2.backend.push;

import com.knuawsteam2.backend.alert.AlertReply;
import com.knuawsteam2.backend.alert.AlertReplyRepository;
import com.knuawsteam2.backend.alert.AlertReplySavedEvent;
import com.knuawsteam2.backend.alert.ReplyStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 아이 응답이 커밋된 뒤 별도 스레드에서 보호자에게 Web Push를 보낸다.
 * 처음 응답하거나 괜찮아요/도와줘요가 바뀐 경우({@code statusChanged == true})에만 보내고, 위치만 바뀐 경우는 건너뛴다.
 * 이벤트의 status 대신 DB의 현재 행을 읽어 최신 상태 기준으로 문구를 만든다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AlertReplyPushListener {

    private final AlertReplyRepository alertReplyRepository;
    private final PushDeliveryService pushDeliveryService;

    @Async("pushExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onReplySaved(AlertReplySavedEvent event) {
        if (!event.statusChanged()) {
            return;
        }
        try {
            AlertReply reply = alertReplyRepository
                    .findWithGuardianByChildIdAndAlertId(event.childId(), event.alertId())
                    .orElse(null);
            if (reply == null) {
                return;
            }
            Long guardianId = reply.getChild().getGuardian().getId();
            PushPayload payload = PushMessageFactory.replyChangedForGuardian(
                    event.alertId(), event.childId(), reply.getChild().getName(), reply.getStatus());
            PushUrgency urgency = reply.getStatus() == ReplyStatus.HELP ? PushUrgency.HIGH : PushUrgency.NORMAL;
            pushDeliveryService.sendToGuardian(guardianId, payload, urgency);
        } catch (Exception e) {
            log.warn("아이 응답 Web Push 발송 실패 alertId={} childId={} cause={}: {}",
                    event.alertId(), event.childId(), e.getClass().getSimpleName(), e.getMessage());
        }
    }
}
