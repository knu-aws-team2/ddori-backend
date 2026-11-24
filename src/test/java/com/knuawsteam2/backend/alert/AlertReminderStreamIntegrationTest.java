package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;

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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AlertReminderStreamIntegrationTest {

    static final String EVENTS = "/api/guardians/me/events";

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
    AlertReminderRepository alertReminderRepository;

    @Autowired
    AlertReplyRepository alertReplyRepository;

    @Autowired
    AlertReminderService alertReminderService;

    @Autowired
    GuardianEventEmitters emitters;

    Guardian guardianA;
    Guardian guardianB;
    Child childA;
    Child childB;
    DisasterAlert alert;

    @BeforeEach
    void setUp() {
        guardianA = guardianRepository.save(new Guardian("remstream-a", "encoded-password", "김보호"));
        guardianB = guardianRepository.save(new Guardian("remstream-b", "encoded-password", "이보호"));
        childA = childRepository.save(new Child(guardianA, "김아이", "대구광역시 북구"));
        childB = childRepository.save(new Child(guardianB, "이아이", "대구광역시 북구"));
        alert = disasterAlertRepository.save(new DisasterAlert(new DisasterMessage(
                "SN-REMSTREAM-1", "원문", "대구광역시 북구", "긴급재난", "지진", Instant.now())));
        alertReminderRepository.save(new AlertReminder(alert, childA));
        alertReminderRepository.save(new AlertReminder(alert, childB));
    }

    @AfterEach
    void cleanUp() {
        emitters.completeAll();
        alertReplyRepository.deleteAll();
        alertReminderRepository.deleteAll();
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

    @Test
    void 응답_없는_아이의_보호자_스트림에_no_response_가_온다() throws Exception {
        MvcResult stream = openStream(guardianA);

        alertReminderService.fire(alert.getId(), 1, Instant.now());

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(body(stream))
                .contains("event:no-response")
                .contains("\"alertId\":" + alert.getId())
                .contains("\"childId\":" + childA.getId())
                .contains("\"remindCount\":1")
                .contains("\"maxRemindCount\":2")
                .contains("\"last\":false")
                .contains("\"remindedAt\":\""));
    }

    @Test
    void 마지막_회차는_last가_true다() throws Exception {
        MvcResult stream = openStream(guardianA);

        alertReminderService.fire(alert.getId(), 1, Instant.now());
        alertReminderService.fire(alert.getId(), 2, Instant.now());

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(body(stream))
                .contains("\"remindCount\":2")
                .contains("\"last\":true"));
    }

    @Test
    void 다른_가족에게는_오지_않는다() throws Exception {
        MvcResult streamA = openStream(guardianA);
        MvcResult streamB = openStream(guardianB);

        alertReminderService.fire(alert.getId(), 1, Instant.now());

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(body(streamB)).contains("\"childId\":" + childB.getId()));
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(body(streamA)).contains("\"childId\":" + childA.getId()));
        assertThat(body(streamB)).doesNotContain("\"childId\":" + childA.getId());
        assertThat(body(streamA)).doesNotContain("\"childId\":" + childB.getId());
    }

    @Test
    void 본문에_위치와_이름이_없다() throws Exception {
        MvcResult stream = openStream(guardianA);

        alertReminderService.fire(alert.getId(), 1, Instant.now());

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(body(stream)).contains("event:no-response"));
        assertThat(body(stream))
                .doesNotContain("latitude")
                .doesNotContain("longitude")
                .doesNotContain("location")
                .doesNotContain("김아이");
    }

    @Test
    void 응답한_아이는_no_response_가_없다() throws Exception {
        alertReplyRepository.save(new AlertReply(childA, alert, ReplyStatus.SAFE, null, Instant.now()));
        MvcResult streamA = openStream(guardianA);
        MvcResult streamB = openStream(guardianB);

        alertReminderService.fire(alert.getId(), 1, Instant.now());

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(body(streamB)).contains("event:no-response"));
        assertThat(body(streamA)).doesNotContain("event:no-response");
    }
}
