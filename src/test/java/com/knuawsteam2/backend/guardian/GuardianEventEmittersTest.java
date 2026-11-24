package com.knuawsteam2.backend.guardian;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.global.security.JwtIssuer;
import com.knuawsteam2.backend.global.security.Role;
import jakarta.servlet.AsyncEvent;
import jakarta.servlet.AsyncListener;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockAsyncContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class GuardianEventEmittersTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtIssuer jwtIssuer;

    @Autowired
    GuardianEventEmitters emitters;

    @Autowired
    GuardianEventProperties properties;

    @AfterEach
    void tearDown() {
        emitters.completeAll();
    }

    MvcResult connect(long guardianId) throws Exception {
        return mockMvc.perform(get("/api/guardians/me/events")
                        .accept(MediaType.TEXT_EVENT_STREAM)
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + jwtIssuer.issueAccessToken(guardianId, Role.GUARDIAN)))
                .andExpect(request().asyncStarted())
                .andReturn();
    }

    String body(MvcResult result) throws Exception {
        return result.getResponse().getContentAsString();
    }

    @Test
    void send는_그_보호자의_연결_모두에_간다() throws Exception {
        MvcResult first = connect(9101);
        MvcResult second = connect(9101);
        MvcResult other = connect(9102);

        emitters.send(9101L, "reply-changed", Map.of("a", 1));

        assertThat(body(first)).contains("event:reply-changed").contains("\"a\":1");
        assertThat(body(second)).contains("event:reply-changed");
        assertThat(body(other)).doesNotContain("reply-changed");
    }

    @Test
    void heartbeat는_열린_모든_연결에_ping_주석을_보낸다() throws Exception {
        MvcResult first = connect(9111);
        MvcResult second = connect(9112);

        emitters.heartbeat();

        assertThat(body(first)).contains(":ping");
        assertThat(body(second)).contains(":ping");
    }

    @Test
    void 끊긴_연결에_보내면_그_연결만_빠지고_다른_연결은_받는다() throws Exception {
        SseEmitter broken = emitters.register(9121L);
        MvcResult alive = connect(9121);
        assertThat(emitters.connectionCount(9121L)).isEqualTo(2);
        broken.complete();

        assertThatCode(() -> emitters.send(9121L, "reply-changed", Map.of("a", 1))).doesNotThrowAnyException();

        assertThat(emitters.connectionCount(9121L)).isEqualTo(1);
        assertThat(body(alive)).contains("event:reply-changed");
    }

    @Test
    void 연결이_없는_보호자에게_보내도_예외가_없다() {
        assertThatCode(() -> emitters.send(9131L, "reply-changed", Map.of("a", 1))).doesNotThrowAnyException();
        assertThat(emitters.connectionCount(9131L)).isZero();
    }

    @Test
    void 연결이_없어도_heartbeat는_예외가_없다() {
        assertThatCode(emitters::heartbeat).doesNotThrowAnyException();
    }

    @Test
    void 종료하면_모든_연결이_끝난다() throws Exception {
        connect(9141);
        connect(9141);
        assertThat(emitters.connectionCount(9141L)).isEqualTo(2);

        emitters.completeAll();

        assertThat(emitters.connectionCount(9141L)).isZero();
    }

    @Test
    void 마지막_연결이_빠진_뒤_새로_등록한_연결은_이벤트를_받는다() throws Exception {
        SseEmitter old = emitters.register(9151L);
        old.complete();
        emitters.send(9151L, "reply-changed", Map.of("a", 1));
        assertThat(emitters.connectionCount(9151L)).isZero();

        MvcResult fresh = connect(9151);
        emitters.send(9151L, "reply-changed", Map.of("a", 2));

        assertThat(emitters.connectionCount(9151L)).isEqualTo(1);
        assertThat(body(fresh)).contains("event:reply-changed").contains("\"a\":2");
    }

    @Test
    void 컨텍스트가_닫히기_시작하면_모든_연결이_끝나고_그_뒤_등록은_바로_끝난다() {
        GuardianEventEmitters closing = new GuardianEventEmitters(properties);
        closing.register(9161L);
        assertThat(closing.connectionCount(9161L)).isEqualTo(1);

        closing.onContextClosed(null);

        assertThat(closing.connectionCount(9161L)).isZero();
        SseEmitter late = closing.register(9161L);
        assertThat(closing.connectionCount(9161L)).isZero();
        assertThatThrownBy(() -> late.send("x")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void 시간이_초과된_연결은_목록에서_빠진다() throws Exception {
        MvcResult result = connect(9171);
        assertThat(emitters.connectionCount(9171L)).isEqualTo(1);

        for (AsyncListener listener : listeners(result)) {
            listener.onTimeout(new AsyncEvent(result.getRequest().getAsyncContext()));
        }

        assertThat(emitters.connectionCount(9171L)).isZero();
    }

    @Test
    void 완료된_연결은_목록에서_빠진다() throws Exception {
        MvcResult result = connect(9181);
        assertThat(emitters.connectionCount(9181L)).isEqualTo(1);

        for (AsyncListener listener : listeners(result)) {
            listener.onComplete(new AsyncEvent(result.getRequest().getAsyncContext()));
        }

        assertThat(emitters.connectionCount(9181L)).isZero();
    }

    java.util.List<AsyncListener> listeners(MvcResult result) {
        return ((MockAsyncContext) result.getRequest().getAsyncContext()).getListeners();
    }
}
