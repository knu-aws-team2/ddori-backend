package com.knuawsteam2.backend.guardian;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 보호자 SSE 스트림 설정.
 *
 * @param timeout           연결 하나를 유지하는 최대 시간. 기본 30분. 넘으면 서버가 끝내고 frontend가 다시 연결한다.
 * @param heartbeatInterval 연결이 살아 있음을 알리는 주석(ping)을 보내는 간격. 기본 15초.
 */
@ConfigurationProperties("guardian.events")
public record GuardianEventProperties(Duration timeout, Duration heartbeatInterval) {

    public GuardianEventProperties {
        if (timeout == null) {
            timeout = Duration.ofMinutes(30);
        }
        if (heartbeatInterval == null) {
            heartbeatInterval = Duration.ofSeconds(15);
        }
    }
}
