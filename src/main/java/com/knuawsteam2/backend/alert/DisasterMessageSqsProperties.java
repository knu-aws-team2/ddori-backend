package com.knuawsteam2.backend.alert;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 재난문자 SQS 수신 설정. {@code enabled}가 true일 때만 읽는다.
 *
 * @param enabled     SQS 수신을 켤지. 기본 false라서 로컬과 테스트에서는 AWS 없이 뜬다.
 * @param queueUrl    재난문자 큐 URL. 켤 때는 꼭 넣는다.
 * @param region      AWS 리전. 비우면 AWS SDK 기본 방식(환경변수 AWS_REGION, ~/.aws/config, EC2 메타데이터)으로 찾는다.
 * @param waitTime    롱 폴링 대기 시간. SQS 최대값인 20초가 기본이다.
 * @param maxMessages 한 번에 받을 메시지 수. 1~10, 기본 10.
 */
@ConfigurationProperties("disaster-message.sqs")
public record DisasterMessageSqsProperties(
        boolean enabled,
        String queueUrl,
        String region,
        Duration waitTime,
        Integer maxMessages) {

    public DisasterMessageSqsProperties {
        if (waitTime == null) {
            waitTime = Duration.ofSeconds(20);
        }
        if (maxMessages == null) {
            maxMessages = 10;
        }
        if (waitTime.isNegative() || waitTime.toSeconds() > 20) {
            throw new IllegalArgumentException("disaster-message.sqs.wait-time은 0~20초여야 한다.");
        }
        if (maxMessages < 1 || maxMessages > 10) {
            throw new IllegalArgumentException("disaster-message.sqs.max-messages는 1~10이어야 한다.");
        }
    }
}
