package com.knuawsteam2.backend.alert;

import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 타이머 큐 메시지 {@code {"alertId","round"}}를 읽어 {@link AlertReminderService#fire}로 넘긴다.
 * 잘못된 본문은 다시 받아도 처리할 수 없으니 로그만 남기고 정상으로 돌아온다(poller가 지운다).
 * 처리 중 오류는 던진다(지우지 않고 다시 받는다).
 */
@Slf4j
@RequiredArgsConstructor
public class SqsReminderHandler {

    private final JsonMapper jsonMapper;
    private final AlertReminderService alertReminderService;

    public void handle(String messageId, String body) {
        ReminderTimerMessage message = parse(messageId, body);
        if (message == null) {
            return;
        }
        int changed = alertReminderService.fire(message.alertId(), message.round(), Instant.now());
        log.info("재알림을 처리했다 messageId={} alertId={} round={} changed={}",
                messageId, message.alertId(), message.round(), changed);
    }

    // 본문은 로그에 남기지 않는다.
    private ReminderTimerMessage parse(String messageId, String body) {
        if (body == null || body.isBlank()) {
            log.warn("재알림 타이머 메시지 본문이 비어 있다. 건너뛴다 messageId={}", messageId);
            return null;
        }
        JsonNode root;
        try {
            root = jsonMapper.readTree(body);
        } catch (JacksonException e) {
            log.warn("재알림 타이머 메시지 JSON 형식 오류. 건너뛴다 messageId={} cause={}",
                    messageId, e.getClass().getSimpleName());
            return null;
        }
        JsonNode alertId = root == null ? null : root.get("alertId");
        JsonNode round = root == null ? null : root.get("round");
        if (alertId == null || round == null
                || !alertId.isIntegralNumber() || !alertId.canConvertToLong()
                || !round.isIntegralNumber() || !round.canConvertToInt()) {
            log.warn("재알림 타이머 메시지에 alertId 또는 round가 없거나 정수가 아니다. 건너뛴다 messageId={}", messageId);
            return null;
        }
        return new ReminderTimerMessage(alertId.longValue(), round.intValue());
    }
}
