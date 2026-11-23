package com.knuawsteam2.backend.alert;

import java.time.Duration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.SmartLifecycle;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.DeleteMessageRequest;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageRequest;

/**
 * 재난문자 SQS 큐를 롱 폴링으로 계속 읽는다. 서버가 뜨면 스레드 하나로 시작하고, 내려가면 멈춘다.
 *
 * <p>메시지를 지우는 기준:
 * <ul>
 *   <li>처리했거나 잘못된 메시지면 지운다. 잘못된 메시지는 다시 받아도 처리할 수 없다.
 *   <li>처리 중 예외(DB 오류 등)가 나면 지우지 않는다. 가시성 제한 시간이 지나면 SQS가 다시 준다.
 * </ul>
 */
@Slf4j
@RequiredArgsConstructor
public class SqsDisasterMessagePoller implements SmartLifecycle {

    private static final Duration ERROR_BACKOFF = Duration.ofSeconds(5);

    private final SqsClient sqsClient;
    private final SqsDisasterMessageHandler handler;
    private final DisasterMessageSqsProperties properties;

    private volatile boolean running;
    private Thread worker;

    @Override
    public void start() {
        running = true;
        worker = Thread.ofPlatform().name("disaster-sqs-poller").daemon(true).start(this::pollLoop);
        log.info("재난문자 SQS 수신을 시작한다");
    }

    @Override
    public void stop() {
        running = false;
        if (worker != null) {
            worker.interrupt();
        }
        log.info("재난문자 SQS 수신을 멈춘다");
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    private void pollLoop() {
        while (running) {
            try {
                pollOnce();
            } catch (Exception e) {
                if (!running) {
                    return;
                }
                log.warn("재난문자 SQS 수신 실패. {}초 뒤 다시 시도한다 cause={}: {}",
                        ERROR_BACKOFF.toSeconds(), e.getClass().getSimpleName(), e.getMessage());
                sleepBackoff();
            }
        }
    }

    /** 한 번 받아서 처리한다. 큐가 비어 있으면 최대 waitTime 동안 기다린다. */
    void pollOnce() {
        ReceiveMessageRequest request = ReceiveMessageRequest.builder()
                .queueUrl(properties.queueUrl())
                .maxNumberOfMessages(properties.maxMessages())
                .waitTimeSeconds((int) properties.waitTime().toSeconds())
                .build();
        for (Message message : sqsClient.receiveMessage(request).messages()) {
            process(message);
        }
    }

    private void process(Message message) {
        try {
            handler.handle(message.messageId(), message.body());
            sqsClient.deleteMessage(DeleteMessageRequest.builder()
                    .queueUrl(properties.queueUrl())
                    .receiptHandle(message.receiptHandle())
                    .build());
        } catch (Exception e) {
            log.error("재난문자 SQS 메시지 처리 실패. 지우지 않고 다시 받는다 messageId={} cause={}: {}",
                    message.messageId(), e.getClass().getSimpleName(), e.getMessage());
        }
    }

    private void sleepBackoff() {
        try {
            Thread.sleep(ERROR_BACKOFF);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            running = false;
        }
    }
}
