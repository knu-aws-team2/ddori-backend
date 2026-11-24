package com.knuawsteam2.backend.guardian;

import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * 보호자별 SSE 연결 목록. EC2 1대 전제로 메모리에 둔다.
 * 같은 emitter에 heartbeat와 이벤트가 동시에 써도 {@code ResponseBodyEmitter}가 내부 쓰기 잠금으로 직렬화한다.
 */
@Slf4j
@Component
public class GuardianEventEmitters {

    private final Map<Long, CopyOnWriteArrayList<SseEmitter>> emitters = new ConcurrentHashMap<>();
    private final GuardianEventProperties properties;

    public GuardianEventEmitters(GuardianEventProperties properties) {
        this.properties = properties;
    }

    /** 연결을 만들어 목록에 넣고 {@code connected} 이벤트를 보낸 뒤 돌려준다. */
    public SseEmitter register(Long guardianId) {
        SseEmitter emitter = new SseEmitter(properties.timeout().toMillis());
        // 추가와 빈 목록 제거(remove)가 같은 맵 연산 잠금 안에서 직렬화되도록 compute 안에서 더한다.
        emitters.compute(guardianId, (id, list) -> {
            CopyOnWriteArrayList<SseEmitter> target = list == null ? new CopyOnWriteArrayList<>() : list;
            target.add(emitter);
            return target;
        });
        emitter.onCompletion(() -> remove(guardianId, emitter));
        emitter.onError(error -> remove(guardianId, emitter));
        emitter.onTimeout(() -> {
            emitter.complete();
            remove(guardianId, emitter);
        });
        trySend(guardianId, emitter, SseEmitter.event().name("connected").data(Map.of(), MediaType.APPLICATION_JSON));
        return emitter;
    }

    /** 그 보호자의 모든 연결에 이벤트를 보낸다. 보내기에 실패한 연결만 목록에서 뺀다. */
    public void send(Long guardianId, String eventName, Object data) {
        List<SseEmitter> targets = emitters.get(guardianId);
        if (targets == null) {
            return;
        }
        for (SseEmitter emitter : targets) {
            trySend(guardianId, emitter, SseEmitter.event().name(eventName).data(data, MediaType.APPLICATION_JSON));
        }
    }

    /** 모든 연결에 SSE 주석 {@code ping}을 보낸다. 프록시가 놀고 있는 연결을 끊지 않게 하고 끊긴 연결을 걸러 낸다. */
    @Scheduled(fixedRateString = "${guardian.events.heartbeat-interval:15s}")
    public void heartbeat() {
        emitters.forEach((guardianId, targets) -> {
            for (SseEmitter emitter : targets) {
                trySend(guardianId, emitter, SseEmitter.event().comment("ping"));
            }
        });
    }

    public int connectionCount(Long guardianId) {
        List<SseEmitter> targets = emitters.get(guardianId);
        return targets == null ? 0 : targets.size();
    }

    @PreDestroy
    public void completeAll() {
        emitters.forEach((guardianId, targets) -> {
            for (SseEmitter emitter : targets) {
                try {
                    emitter.complete();
                } catch (RuntimeException e) {
                    log.debug("SSE 연결 종료 중 예외를 무시한다. guardianId={}", guardianId, e);
                }
            }
        });
        emitters.clear();
    }

    private void trySend(Long guardianId, SseEmitter emitter, SseEmitter.SseEventBuilder event) {
        try {
            emitter.send(event);
        } catch (IOException | IllegalStateException e) {
            // 끊긴 연결이다. 그 연결만 뺀다. completeWithError는 이미 끊긴 응답에 또 쓰므로 부르지 않는다.
            log.debug("SSE 전송에 실패해 연결을 뺀다. guardianId={}", guardianId, e);
            remove(guardianId, emitter);
        }
    }

    private void remove(Long guardianId, SseEmitter emitter) {
        emitters.computeIfPresent(guardianId, (id, list) -> {
            list.remove(emitter);
            return list.isEmpty() ? null : list;
        });
    }
}
