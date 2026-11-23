package com.knuawsteam2.backend.alert;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * SQS 메시지 본문을 {@link DisasterMessage}로 바꿔 모의 재난문자 API와 같은 {@link DisasterAlertService#receive}로 넘긴다.
 * 같은 문자가 여러 번 와도 서비스가 일련번호로 거른다.
 */
@Slf4j
@RequiredArgsConstructor
public class SqsDisasterMessageHandler {

    private final JsonMapper jsonMapper;
    private final Validator validator;
    private final DisasterAlertService disasterAlertService;

    /**
     * 잘못된 메시지(JSON 형식 오류, 필수값 누락)는 로그만 남기고 false를 돌려준다. 다시 받아도 처리할 수 없으니 지워도 된다.
     * 저장 중 오류처럼 다시 시도하면 될 수 있는 실패는 예외로 던진다.
     *
     * @return 처리했으면 true, 잘못된 메시지면 false
     */
    public boolean handle(String messageId, String body) {
        Optional<DisasterMessage> message = toDisasterMessage(messageId, body);
        if (message.isEmpty()) {
            return false;
        }
        DisasterAlertService.ReceiveResult result = disasterAlertService.receive(message.get());
        if (result.created()) {
            log.info("SQS 재난문자로 알림을 만들었다 messageId={} serialNumber={} alertId={}",
                    messageId, message.get().serialNumber(), result.alert().getId());
        } else {
            log.debug("이미 받은 재난문자 messageId={} serialNumber={}", messageId, message.get().serialNumber());
        }
        return true;
    }

    // 로그에는 메시지 id, 오류 종류, 필드 이름만 남긴다. 본문은 남기지 않는다.
    Optional<DisasterMessage> toDisasterMessage(String messageId, String body) {
        SqsDisasterMessage payload;
        try {
            payload = jsonMapper.readValue(body, SqsDisasterMessage.class);
        } catch (JacksonException e) {
            log.warn("SQS 재난문자 JSON 형식 오류. 건너뛴다 messageId={} cause={}", messageId, e.getClass().getSimpleName());
            return Optional.empty();
        }
        if (payload == null) {
            log.warn("SQS 재난문자 본문이 비어 있다. 건너뛴다 messageId={}", messageId);
            return Optional.empty();
        }

        Set<ConstraintViolation<SqsDisasterMessage>> violations = validator.validate(payload);
        if (!violations.isEmpty()) {
            String fields = violations.stream()
                    .map(v -> v.getPropertyPath().toString())
                    .sorted()
                    .distinct()
                    .collect(Collectors.joining(","));
            log.warn("SQS 재난문자 필수값 누락 또는 길이 초과. 건너뛴다 messageId={} fields={}", messageId, fields);
            return Optional.empty();
        }

        try {
            return Optional.of(payload.toDisasterMessage(Instant.parse(payload.issuedAt())));
        } catch (DateTimeParseException e) {
            log.warn("SQS 재난문자 issuedAt 형식 오류. 건너뛴다 messageId={}", messageId);
            return Optional.empty();
        }
    }
}
