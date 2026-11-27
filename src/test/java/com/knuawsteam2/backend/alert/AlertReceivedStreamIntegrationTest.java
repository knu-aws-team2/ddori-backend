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
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.util.StringUtils;

/**
 * 커밋 뒤 다른 스레드에서 도는 리스너를 보므로 @Transactional 을 쓰지 않고, 만든 데이터를 직접 지운다.
 * 보호자 스트림 실행기는 스레드 하나에 큐로 차례대로 보낸다. "오지 않는다"는 뒤에 보낸 알림의 이벤트를 받은 뒤 확인한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AlertReceivedStreamIntegrationTest {

    static final String EVENTS = "/api/guardians/me/events";
    static final String DAEGU = "대구광역시 북구";
    static final String SEOUL = "서울특별시 종로구";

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
    DisasterAlertService disasterAlertService;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    GuardianEventEmitters emitters;

    Guardian guardianA;
    Guardian guardianB;
    Child childA;

    static final Instant ISSUED_AT = Instant.parse("2026-11-26T05:46:00Z");
    static final Instant REGISTERED_BEFORE = ISSUED_AT.minus(Duration.ofHours(1));

    @BeforeEach
    void setUp() {
        guardianA = guardianRepository.save(new Guardian("recvstream-a", "encoded-password", "김보호"));
        guardianB = guardianRepository.save(new Guardian("recvstream-b", "encoded-password", "이보호"));
        childA = childRegisteredAt(guardianA, "김아이", DAEGU, REGISTERED_BEFORE);
    }

    Child childRegisteredAt(Guardian owner, String name, String region, Instant createdAt) {
        Child saved = childRepository.save(new Child(owner, name, region));
        jdbcTemplate.update("UPDATE child SET created_at = ? WHERE id = ?", Timestamp.from(createdAt), saved.getId());
        return childRepository.findById(saved.getId()).orElseThrow();
    }

    @AfterEach
    void cleanUp() {
        emitters.completeAll();
        jdbcTemplate.update("DELETE FROM alert_reminder");
        disasterAlertRepository.deleteAll();
        childRepository.deleteAll();
        guardianRepository.deleteAll();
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
        return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    DisasterAlert receive(String serial, String region) {
        return receive(serial, region, ISSUED_AT);
    }

    DisasterAlert receive(String serial, String region, Instant issuedAt) {
        return disasterAlertService.receive(new DisasterMessage(
                serial, "원문 재난문자", region, "긴급재난", "지진", issuedAt)).alert();
    }

    static String alertIdOf(DisasterAlert alert) {
        return "\"alertId\":" + alert.getId() + ",";
    }

    @Test
    void 알림이_생기면_지역이_맞는_아이의_보호자에게_alert_received_가_온다() throws Exception {
        MvcResult stream = openStream(guardianA);

        DisasterAlert alert = receive("SN-RECV-1", DAEGU);

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(body(stream))
                .contains("event:alert-received")
                .contains(alertIdOf(alert))
                .contains("\"disasterType\":\"지진\"")
                .contains("\"issuedAt\":\"2026-11-26T05:46:00Z\"")
                .contains("\"childIds\":[" + childA.getId() + "]"));
        assertThat(StringUtils.countOccurrencesOf(body(stream), "event:alert-received")).isEqualTo(1);
    }

    @Test
    void 한_보호자의_아이_둘이_대상이면_이벤트_하나에_둘_다_들어간다() throws Exception {
        Child sibling = childRegisteredAt(guardianA, "김동생", DAEGU, REGISTERED_BEFORE);
        MvcResult stream = openStream(guardianA);

        receive("SN-RECV-2", DAEGU);

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(body(stream))
                .contains("\"childIds\":[" + childA.getId() + "," + sibling.getId() + "]"));
        assertThat(StringUtils.countOccurrencesOf(body(stream), "event:alert-received")).isEqualTo(1);
    }

    @Test
    void 지역이_맞지_않는_아이의_보호자에게는_오지_않는다() throws Exception {
        Child seoulChild = childRegisteredAt(guardianB, "이아이", SEOUL, REGISTERED_BEFORE);
        MvcResult streamB = openStream(guardianB);

        DisasterAlert daegu = receive("SN-RECV-3", DAEGU);
        DisasterAlert seoul = receive("SN-RECV-4", SEOUL);

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(body(streamB))
                .contains(alertIdOf(seoul))
                .contains("\"childIds\":[" + seoulChild.getId() + "]"));
        assertThat(body(streamB)).doesNotContain(alertIdOf(daegu));
    }

    @Test
    void 이미_있던_일련번호로_다시_받으면_보내지_않는다() throws Exception {
        MvcResult stream = openStream(guardianA);

        DisasterAlert first = receive("SN-RECV-5", DAEGU);
        receive("SN-RECV-5", DAEGU);
        DisasterAlert next = receive("SN-RECV-6", DAEGU);

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(body(stream)).contains(alertIdOf(next)));
        assertThat(StringUtils.countOccurrencesOf(body(stream), alertIdOf(first))).isEqualTo(1);
    }

    @Test
    void 스트림에_연결되지_않은_보호자는_건너뛴다() throws Exception {
        childRepository.save(new Child(guardianB, "이아이", DAEGU));
        MvcResult streamA = openStream(guardianA);

        DisasterAlert alert = receive("SN-RECV-7", DAEGU);

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(body(streamA))
                .contains(alertIdOf(alert))
                .contains("\"childIds\":[" + childA.getId() + "]"));
    }

    @Test
    void 같은_보호자의_연결_두_개_모두_alert_received_를_받는다() throws Exception {
        MvcResult first = openStream(guardianA);
        MvcResult second = openStream(guardianA);

        DisasterAlert alert = receive("SN-RECV-9", DAEGU);

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            assertThat(body(first)).contains("event:alert-received").contains(alertIdOf(alert));
            assertThat(body(second)).contains("event:alert-received").contains(alertIdOf(alert));
        });
    }

    @Test
    void 지역이_없는_아이는_childIds에서_빠진다() throws Exception {
        childRepository.save(new Child(guardianA, "지역없는아이", null));
        MvcResult stream = openStream(guardianA);

        DisasterAlert alert = receive("SN-RECV-10", DAEGU);

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(body(stream))
                .contains(alertIdOf(alert))
                .contains("\"childIds\":[" + childA.getId() + "]"));
    }

    @Test
    void 본문에_원문과_아이_이름이_없다() throws Exception {
        MvcResult stream = openStream(guardianA);

        receive("SN-RECV-8", DAEGU);

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(body(stream)).contains("event:alert-received"));
        assertThat(body(stream))
                .doesNotContain("원문 재난문자")
                .doesNotContain("김아이")
                .doesNotContain(DAEGU);
    }

    @Test
    void 아이_등록_이전에_발송된_알림이_뒤늦게_들어오면_alert_received가_오지_않는다() throws Exception {
        Child newlyRegistered = childRegisteredAt(guardianB, "신규아이", SEOUL, ISSUED_AT.plus(Duration.ofMinutes(5)));
        MvcResult streamB = openStream(guardianB);

        DisasterAlert oldAlert = receive("SN-RECV-OLD", SEOUL, ISSUED_AT);
        DisasterAlert freshAlert = receive("SN-RECV-NEW", SEOUL, ISSUED_AT.plus(Duration.ofMinutes(10)));

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(body(streamB))
                .contains(alertIdOf(freshAlert))
                .contains("\"childIds\":[" + newlyRegistered.getId() + "]"));
        assertThat(body(streamB)).doesNotContain(alertIdOf(oldAlert));
    }
}
