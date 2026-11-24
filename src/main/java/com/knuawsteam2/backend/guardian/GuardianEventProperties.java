package com.knuawsteam2.backend.guardian;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 보호자 SSE 스트림 설정. heartbeat 간격({@code guardian.events.heartbeat-interval}, 기본 15초)은
 * {@code GuardianEventEmitters.heartbeat()}의 {@code @Scheduled}가 직접 읽는다.
 *
 * @param timeout 연결 하나를 유지하는 최대 시간. 기본 30분. 넘으면 서버가 끝내고 frontend가 다시 연결한다.
 */
@ConfigurationProperties("guardian.events")
public record GuardianEventProperties(Duration timeout) {

    public GuardianEventProperties {
        if (timeout == null) {
            timeout = Duration.ofMinutes(30);
        }
    }
}
