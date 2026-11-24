package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.account.Guardian;
import com.knuawsteam2.backend.account.GuardianRepository;
import com.knuawsteam2.backend.global.security.JwtIssuer;
import com.knuawsteam2.backend.global.security.Role;
import com.knuawsteam2.backend.guardian.GuardianEventEmitters;
import java.time.Duration;
import java.time.Instant;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AlertReplyStreamIntegrationTest {

    static final String EVENTS = "/api/guardians/me/events";
    static final ReplyLocation LOCATION = new ReplyLocation(35.8858, 128.5828, 25.0);
    static final ReplyLocation MOVED = new ReplyLocation(35.8859, 128.5829, 20.0);

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtIssuer jwtIssuer;

    @Autowired
    GuardianRepository guardianRepository;

    @Autowired
    ChildRepository childRepository;

    @Autowired
    DisasterAlertRepository disasterAlertRepository;

    @Autowired
    AlertReplyRepository alertReplyRepository;

    @MockitoSpyBean
    GuardianEventEmitters emitters;

    Guardian guardianA;
    Guardian guardianB;
    Child childA;
    Child childB;
    DisasterAlert alert;

    @BeforeEach
    void setUp() {
        guardianA = guardianRepository.save(new Guardian("stream-a", "encoded-password", "김보호"));
        guardianB = guardianRepository.save(new Guardian("stream-b", "encoded-password", "이보호"));
        childA = childRepository.save(new Child(guardianA, "김아이", "대구광역시 북구"));
        childB = childRepository.save(new Child(guardianB, "이아이", "대구광역시 북구"));
        alert = disasterAlertRepository.save(new DisasterAlert(new DisasterMessage(
                "SN-STREAM-1", "원문", "대구광역시 북구", "긴급재난", "지진", Instant.now())));
    }

    @AfterEach
    void cleanUp() {
        emitters.completeAll();
        alertReplyRepository.deleteAll();
        childRepository.deleteAll();
        guardianRepository.deleteAll();
        disasterAlertRepository.deleteAll();
    }

    MvcResult openStream(Guardian guardian) throws Exception {
        MvcResult result = mockMvc.perform(get(EVENTS)
                        .accept(MediaType.TEXT_EVENT_STREAM)
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + jwtIssuer.issueAccessToken(guardian.getId(), Role.GUARDIAN)))
                .andExpect(request().asyncStarted())
                .andReturn();
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(body(result)).contains("event:connected"));
        return result;
    }

    String body(MvcResult result) throws Exception {
        return result.getResponse().getContentAsString();
    }

    void reply(Child child, ReplyStatus status, ReplyLocation location) throws Exception {
        String json = location == null
                ? "{\"status\":\"%s\"}".formatted(status)
                : "{\"status\":\"%s\",\"location\":{\"latitude\":%s,\"longitude\":%s,\"accuracyMeters\":%s}}"
                        .formatted(status, location.latitude(), location.longitude(), location.accuracyMeters());
        mockMvc.perform(put("/api/children/me/alerts/{id}/reply", alert.getId())
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + jwtIssuer.issueAccessToken(child.getId(), Role.CHILD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk());
    }

    int count(String text, String token) {
        Matcher matcher = Pattern.compile(Pattern.quote(token)).matcher(text);
        int n = 0;
        while (matcher.find()) {
            n++;
        }
        return n;
    }

    @Test
    void 내_아이가_도와줘요를_보내면_reply_changed가_온다() throws Exception {
        MvcResult stream = openStream(guardianA);

        reply(childA, ReplyStatus.HELP, LOCATION);

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(body(stream))
                .contains("event:reply-changed")
                .contains("\"childId\":" + childA.getId())
                .contains("\"status\":\"HELP\"")
                .contains("\"latitude\":35.8858")
                .contains("\"respondedAt\":\"")
                .contains("\"statusChanged\":true"));
    }

    @Test
    void 다른_가족의_응답은_오지_않는다() throws Exception {
        MvcResult streamA = openStream(guardianA);
        MvcResult streamB = openStream(guardianB);

        reply(childB, ReplyStatus.SAFE, null);

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(body(streamB)).contains("\"childId\":" + childB.getId()));
        assertThat(body(streamA)).doesNotContain("\"childId\":" + childB.getId());
    }

    @Test
    void 같은_보호자의_연결_두_개_모두_받는다() throws Exception {
        MvcResult first = openStream(guardianA);
        MvcResult second = openStream(guardianA);

        reply(childA, ReplyStatus.SAFE, null);

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            assertThat(body(first)).contains("event:reply-changed");
            assertThat(body(second)).contains("event:reply-changed");
        });
    }

    @Test
    void 괜찮아요로_바꾸면_location이_null이다() throws Exception {
        MvcResult stream = openStream(guardianA);
        reply(childA, ReplyStatus.HELP, LOCATION);
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(body(stream)).contains("\"status\":\"HELP\""));

        reply(childA, ReplyStatus.SAFE, null);

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(body(stream))
                .contains("\"status\":\"SAFE\"")
                .contains("\"location\":null"));
    }

    @Test
    void 위치만_바꾸면_statusChanged가_false다() throws Exception {
        MvcResult stream = openStream(guardianA);
        reply(childA, ReplyStatus.HELP, LOCATION);
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(body(stream)).contains("\"statusChanged\":true"));

        reply(childA, ReplyStatus.HELP, MOVED);

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(body(stream))
                .contains("\"statusChanged\":false")
                .contains("\"latitude\":35.8859"));
    }

    @Test
    void 같은_값을_다시_보내면_이벤트가_없다() throws Exception {
        MvcResult stream = openStream(guardianA);

        reply(childA, ReplyStatus.SAFE, null);
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(body(stream)).contains("event:reply-changed"));
        reply(childA, ReplyStatus.SAFE, null);
        // 두 번째 PUT 이 만들 이벤트가 있다면 도착할 시간을 준다.
        Thread.sleep(500);

        assertThat(count(body(stream), "event:reply-changed")).isEqualTo(1);
    }

    @Test
    void 보내기가_실패해도_아이_응답은_200이고_저장된다() throws Exception {
        MvcResult stream = openStream(guardianA);
        // 첫 전송만 실패하고 이후에는 실제 전송을 한다.
        doThrow(new RuntimeException("전송 실패")).doCallRealMethod()
                .when(emitters).send(any(), eq("reply-changed"), any());

        reply(childA, ReplyStatus.SAFE, null);

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                verify(emitters, times(1)).send(eq(guardianA.getId()), eq("reply-changed"), any()));
        assertThat(alertReplyRepository.findByChildIdAndAlertId(childA.getId(), alert.getId())).isPresent();
        assertThat(body(stream)).doesNotContain("event:reply-changed");

        reply(childA, ReplyStatus.HELP, LOCATION);

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(body(stream))
                .contains("event:reply-changed")
                .contains("\"status\":\"HELP\""));
    }
}
