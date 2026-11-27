package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.account.Guardian;
import com.knuawsteam2.backend.account.GuardianRepository;
import com.knuawsteam2.backend.global.security.JwtIssuer;
import com.knuawsteam2.backend.global.security.Role;
import jakarta.persistence.EntityManager;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class ChildAlertReplyControllerTest {

    static final String DAEGU_BUKGU = "대구광역시 북구";
    static final String LOCATION_JSON = """
            {"latitude":35.8858,"longitude":128.5828,"accuracyMeters":25.0}""";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    EntityManager entityManager;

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

    final AtomicInteger serial = new AtomicInteger();
    Guardian guardian;
    Child childA;
    Child childB;
    String tokenA;
    String tokenB;
    DisasterAlert alert;
    DisasterAlert busanAlert;

    @BeforeEach
    void setUp() {
        guardian = guardianRepository.save(new Guardian("parent01", "encoded-password", "김보호"));
        Instant tenDaysAgo = Instant.now().minus(Duration.ofDays(10));
        childA = registeredChild("김아이", DAEGU_BUKGU, tenDaysAgo);
        childB = registeredChild("이아이", DAEGU_BUKGU, tenDaysAgo);
        tokenA = jwtIssuer.issueAccessToken(childA.getId(), Role.CHILD);
        tokenB = jwtIssuer.issueAccessToken(childB.getId(), Role.CHILD);
        alert = newAlert(DAEGU_BUKGU);
        busanAlert = newAlert("부산광역시 북구");
    }

    Child registeredChild(String name, String region, Instant createdAt) {
        Child saved = childRepository.save(
                new Child(guardianRepository.getReferenceById(guardian.getId()), name, region));
        entityManager.flush();
        entityManager.createNativeQuery("UPDATE child SET created_at = :createdAt WHERE id = :id")
                .setParameter("createdAt", createdAt)
                .setParameter("id", saved.getId())
                .executeUpdate();
        entityManager.clear();
        guardian = guardianRepository.findById(guardian.getId()).orElseThrow();
        return childRepository.findById(saved.getId()).orElseThrow();
    }

    DisasterAlert newAlert(String region) {
        return newAlert(region, Instant.now());
    }

    DisasterAlert newAlert(String region, Instant issuedAt) {
        return disasterAlertRepository.save(new DisasterAlert(new DisasterMessage(
                "SN-" + serial.incrementAndGet(), "원문", region, "긴급재난", "지진", issuedAt)));
    }

    ResultActions reply(String token, Long alertId, String body) throws Exception {
        return mockMvc.perform(put("/api/children/me/alerts/" + alertId + "/reply")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    @Test
    void 괜찮아요를_저장하고_위치는_null() throws Exception {
        reply(tokenA, alert.getId(), "{\"status\":\"SAFE\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alertId").value(alert.getId()))
                .andExpect(jsonPath("$.status").value("SAFE"))
                .andExpect(jsonPath("$.location").value(nullValue()))
                .andExpect(jsonPath("$.respondedAt").isString());

        assertThat(alertReplyRepository.findByChildIdAndAlertId(childA.getId(), alert.getId()))
                .get().extracting(AlertReply::getStatus).isEqualTo(ReplyStatus.SAFE);
    }

    @Test
    void 도와줘요를_위치와_함께_저장한다() throws Exception {
        reply(tokenA, alert.getId(), "{\"status\":\"HELP\",\"location\":" + LOCATION_JSON + "}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("HELP"))
                .andExpect(jsonPath("$.location.latitude").value(35.8858))
                .andExpect(jsonPath("$.location.longitude").value(128.5828))
                .andExpect(jsonPath("$.location.accuracyMeters").value(25.0));

        assertThat(alertReplyRepository.findByChildIdAndAlertId(childA.getId(), alert.getId()).orElseThrow()
                .getLocation()).isEqualTo(new ReplyLocation(35.8858, 128.5828, 25.0));
    }

    @Test
    void 도와줘요는_위치_없이도_저장한다() throws Exception {
        reply(tokenA, alert.getId(), "{\"status\":\"HELP\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("HELP"))
                .andExpect(jsonPath("$.location").value(nullValue()));
    }

    @Test
    void 괜찮아요에_위치를_보내면_400_LOCATION_NOT_ALLOWED이고_저장하지_않는다() throws Exception {
        reply(tokenA, alert.getId(), "{\"status\":\"SAFE\",\"location\":" + LOCATION_JSON + "}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("LOCATION_NOT_ALLOWED"));

        assertThat(alertReplyRepository.findByChildIdAndAlertId(childA.getId(), alert.getId())).isEmpty();
    }

    @Test
    void 위도가_범위_밖이면_400_INVALID_INPUT() throws Exception {
        reply(tokenA, alert.getId(),
                "{\"status\":\"HELP\",\"location\":{\"latitude\":91,\"longitude\":128.5}}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value("location.latitude"));
    }

    @Test
    void 위도만_보내면_400_INVALID_INPUT() throws Exception {
        reply(tokenA, alert.getId(), "{\"status\":\"HELP\",\"location\":{\"latitude\":35.8}}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value("location.longitude"));
    }

    @Test
    void status가_없으면_400_INVALID_INPUT() throws Exception {
        reply(tokenA, alert.getId(), "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value("status"));
    }

    @Test
    void status가_목록_밖이면_400_INVALID_REQUEST_BODY() throws Exception {
        reply(tokenA, alert.getId(), "{\"status\":\"MAYBE\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST_BODY"));
    }

    @Test
    void 다른_지역_알림은_404_ALERT_NOT_FOUND이고_저장하지_않는다() throws Exception {
        reply(tokenA, busanAlert.getId(), "{\"status\":\"SAFE\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ALERT_NOT_FOUND"));

        assertThat(alertReplyRepository.findByChildIdAndAlertId(childA.getId(), busanAlert.getId())).isEmpty();
    }

    @Test
    void 일주일이_지난_알림에_응답하면_404_ALERT_NOT_FOUND이고_저장하지_않는다() throws Exception {
        DisasterAlert old = newAlert(DAEGU_BUKGU, Instant.now().minus(Duration.ofDays(8)));

        reply(tokenA, old.getId(), "{\"status\":\"SAFE\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ALERT_NOT_FOUND"));

        assertThat(alertReplyRepository.findByChildIdAndAlertId(childA.getId(), old.getId())).isEmpty();
    }

    @Test
    void 일주일이_되기_직전_알림에는_응답할_수_있다() throws Exception {
        DisasterAlert recent = newAlert(DAEGU_BUKGU, Instant.now().minus(Duration.ofDays(7).minusMinutes(1)));

        reply(tokenA, recent.getId(), "{\"status\":\"SAFE\"}")
                .andExpect(status().isOk());
    }

    @Test
    void 아이_등록_이전에_발송된_알림에_응답하면_404_ALERT_NOT_FOUND이고_저장하지_않는다() throws Exception {
        Instant registeredAt = Instant.now().minus(Duration.ofMinutes(10)).truncatedTo(ChronoUnit.MICROS);
        Child newlyRegistered = registeredChild("신규아이", DAEGU_BUKGU, registeredAt);
        String token = jwtIssuer.issueAccessToken(newlyRegistered.getId(), Role.CHILD);
        DisasterAlert before = newAlert(DAEGU_BUKGU, registeredAt.minus(Duration.ofMinutes(30)));

        reply(token, before.getId(), "{\"status\":\"SAFE\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ALERT_NOT_FOUND"));

        assertThat(alertReplyRepository.findByChildIdAndAlertId(newlyRegistered.getId(), before.getId())).isEmpty();
    }

    @Test
    void 아이_등록_시각과_같은_시각에_발송된_알림에는_응답할_수_있다() throws Exception {
        Instant registeredAt = Instant.now().minus(Duration.ofMinutes(10)).truncatedTo(ChronoUnit.MICROS);
        Child newlyRegistered = registeredChild("동시각아이", DAEGU_BUKGU, registeredAt);
        String token = jwtIssuer.issueAccessToken(newlyRegistered.getId(), Role.CHILD);
        DisasterAlert atSameTime = newAlert(DAEGU_BUKGU, registeredAt);

        reply(token, atSameTime.getId(), "{\"status\":\"SAFE\"}")
                .andExpect(status().isOk());
    }

    @Test
    void 없는_알림은_404() throws Exception {
        reply(tokenA, 999_999L, "{\"status\":\"SAFE\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ALERT_NOT_FOUND"));
    }

    @Test
    void 지역이_없는_아이는_404() throws Exception {
        Child noRegion = childRepository.save(new Child(guardian, "무지역", null));
        String token = jwtIssuer.issueAccessToken(noRegion.getId(), Role.CHILD);

        reply(token, alert.getId(), "{\"status\":\"SAFE\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ALERT_NOT_FOUND"));
    }

    @Test
    void 아이_A가_응답해도_아이_B의_응답은_그대로다() throws Exception {
        reply(tokenB, alert.getId(), "{\"status\":\"HELP\"}").andExpect(status().isOk());
        reply(tokenA, alert.getId(), "{\"status\":\"SAFE\"}").andExpect(status().isOk());

        assertThat(alertReplyRepository.findByChildIdAndAlertId(childB.getId(), alert.getId()).orElseThrow()
                .getStatus()).isEqualTo(ReplyStatus.HELP);
    }

    @Test
    void 도와줘요에서_괜찮아요로_바꾸면_위치가_지워진다() throws Exception {
        reply(tokenA, alert.getId(), "{\"status\":\"HELP\",\"location\":" + LOCATION_JSON + "}")
                .andExpect(status().isOk());

        reply(tokenA, alert.getId(), "{\"status\":\"SAFE\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SAFE"))
                .andExpect(jsonPath("$.location").value(nullValue()));

        assertThat(alertReplyRepository.findByChildIdAndAlertId(childA.getId(), alert.getId()).orElseThrow()
                .getLocation()).isNull();
    }

    @Test
    void 위치_없는_도와줘요를_다시_보내면_이전_위치가_남는다() throws Exception {
        String first = reply(tokenA, alert.getId(), "{\"status\":\"HELP\",\"location\":" + LOCATION_JSON + "}")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String firstRespondedAt = com.jayway.jsonpath.JsonPath.read(first, "$.respondedAt");
        entityManager.flush();
        entityManager.clear();

        reply(tokenA, alert.getId(), "{\"status\":\"HELP\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.location.latitude").value(35.8858))
                .andExpect(jsonPath("$.respondedAt").value(firstRespondedAt));
    }

    @Test
    void 같은_값을_다시_보내면_200이고_한_줄이다() throws Exception {
        String first = reply(tokenA, alert.getId(), "{\"status\":\"SAFE\"}")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String firstRespondedAt = com.jayway.jsonpath.JsonPath.read(first, "$.respondedAt");
        entityManager.flush();
        entityManager.clear();

        reply(tokenA, alert.getId(), "{\"status\":\"SAFE\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.respondedAt").value(firstRespondedAt));

        assertThat(alertReplyRepository.findByChildIdAndAlertId(childA.getId(), alert.getId())).isPresent();
    }

    @Test
    void 보호자_토큰은_403_FORBIDDEN() throws Exception {
        String token = jwtIssuer.issueAccessToken(guardian.getId(), Role.GUARDIAN);

        reply(token, alert.getId(), "{\"status\":\"SAFE\"}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void 토큰이_없으면_401() throws Exception {
        mockMvc.perform(put("/api/children/me/alerts/" + alert.getId() + "/reply")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"SAFE\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void 토큰의_아이가_없으면_401_UNAUTHORIZED() throws Exception {
        String token = jwtIssuer.issueAccessToken(999_999L, Role.CHILD);

        reply(token, alert.getId(), "{\"status\":\"SAFE\"}")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }
}
