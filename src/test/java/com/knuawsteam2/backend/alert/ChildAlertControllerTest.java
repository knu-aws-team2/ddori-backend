package com.knuawsteam2.backend.alert;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class ChildAlertControllerTest {

    static final String DAEGU_BUKGU = "대구광역시 북구";
    static final String LIST = "/api/children/me/alerts";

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

    @Autowired
    AlertReminderRepository alertReminderRepository;

    @Autowired
    AlertReminderService alertReminderService;

    final AtomicInteger serial = new AtomicInteger();
    Guardian guardian;
    Child child;
    String childToken;

    @BeforeEach
    void setUp() {
        guardian = guardianRepository.save(new Guardian("parent01", "encoded-password", "김보호"));
        child = registeredChild("김아이", DAEGU_BUKGU, Instant.now().minus(Duration.ofDays(10)));
        childToken = jwtIssuer.issueAccessToken(child.getId(), Role.CHILD);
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

    DisasterAlert pending(String region, String type, Instant issuedAt) {
        return disasterAlertRepository.save(new DisasterAlert(new DisasterMessage(
                "SN-" + serial.incrementAndGet(), "원문 " + type, region, "긴급재난", type, issuedAt)));
    }

    DisasterAlert done(String region, String type, Instant issuedAt) {
        DisasterAlert alert = new DisasterAlert(new DisasterMessage(
                "SN-" + serial.incrementAndGet(), "원문 " + type, region, "긴급재난", type, issuedAt));
        alert.completeConversion(
                new EasyMessage("위에서 물건이 떨어질 수 있어요.", List.of(new Term("낙하물", "위에서 떨어지는 물건"))), "test");
        return disasterAlertRepository.save(alert);
    }

    DisasterAlert failed(String region, String type, Instant issuedAt) {
        DisasterAlert alert = new DisasterAlert(new DisasterMessage(
                "SN-" + serial.incrementAndGet(), "원문 " + type, region, "긴급재난", type, issuedAt));
        alert.failConversion();
        return disasterAlertRepository.save(alert);
    }

    @Test
    void 내_지역_알림만_최신순으로_돌려준다() throws Exception {
        Instant now = Instant.now();
        DisasterAlert a = pending(DAEGU_BUKGU, "지진", now.minus(Duration.ofHours(1)));
        DisasterAlert b = pending(DAEGU_BUKGU, "지진", now.minus(Duration.ofMinutes(30)));
        pending("부산광역시 북구", "지진", now.minus(Duration.ofMinutes(10)));

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(b.getId()))
                .andExpect(jsonPath("$[1].id").value(a.getId()));
    }

    @Test
    void 시도_전체_알림도_나온다() throws Exception {
        DisasterAlert a = pending("대구광역시 전체", "지진", Instant.now().minus(Duration.ofMinutes(5)));

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(a.getId()));
    }

    @Test
    void 변환이_끝난_알림은_쉬운_말과_단어_풀이를_돌려준다() throws Exception {
        done(DAEGU_BUKGU, "낙하물", Instant.now().minus(Duration.ofMinutes(5)));

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].conversionStatus").value("DONE"))
                .andExpect(jsonPath("$[0].easyMessage").value("위에서 물건이 떨어질 수 있어요."))
                .andExpect(jsonPath("$[0].terms[0].word").value("낙하물"))
                .andExpect(jsonPath("$[0].terms[0].meaning").value("위에서 떨어지는 물건"))
                .andExpect(jsonPath("$[0].originalMessage").value("원문 낙하물"))
                .andExpect(jsonPath("$[0].convertedBy").doesNotExist())
                .andExpect(jsonPath("$[0].serialNumber").doesNotExist())
                .andExpect(jsonPath("$[0].regionName").doesNotExist());
    }

    @Test
    void 변환_대기나_실패면_기본_문장과_빈_단어_풀이() throws Exception {
        Instant now = Instant.now();
        pending(DAEGU_BUKGU, "지진", now.minus(Duration.ofMinutes(10)));
        failed(DAEGU_BUKGU, "호우", now.minus(Duration.ofMinutes(20)));

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].conversionStatus").value("PENDING"))
                .andExpect(jsonPath("$[0].easyMessage")
                        .value("땅이 흔들리는 지진 알림이 왔어요. 가까운 어른과 함께 안내를 확인해요."))
                .andExpect(jsonPath("$[0].terms.length()").value(0))
                .andExpect(jsonPath("$[1].conversionStatus").value("FAILED"))
                .andExpect(jsonPath("$[1].easyMessage")
                        .value("비가 아주 많이 온다는 알림이 왔어요. 가까운 어른과 함께 안내를 확인해요."))
                .andExpect(jsonPath("$[1].terms.length()").value(0));
    }

    @Test
    void 알_수_없는_재난_종류는_일반_기본_문장() throws Exception {
        pending(DAEGU_BUKGU, "기타", Instant.now().minus(Duration.ofMinutes(5)));

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].easyMessage")
                        .value("재난 알림이 왔어요. 가까운 어른과 함께 안내를 확인해요."));
    }

    @Test
    void 일주일이_지난_알림은_목록에_없다() throws Exception {
        pending(DAEGU_BUKGU, "지진", Instant.now().minus(Duration.ofDays(8)));

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void 스물한_건이면_최신_스무_건만_돌려준다() throws Exception {
        Instant now = Instant.now();
        DisasterAlert oldest = null;
        DisasterAlert newest = null;
        for (int i = 0; i < 21; i++) {
            DisasterAlert alert = pending(DAEGU_BUKGU, "지진", now.minus(Duration.ofMinutes(100 - i)));
            if (i == 0) {
                oldest = alert;
            }
            newest = alert;
        }

        String body = mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(20))
                .andExpect(jsonPath("$[0].id").value(newest.getId()))
                .andReturn().getResponse().getContentAsString();
        org.assertj.core.api.Assertions.assertThat(body).doesNotContain("\"id\":" + oldest.getId() + ",");
    }

    @Test
    void 같은_시각_알림은_id_내림차순() throws Exception {
        Instant issuedAt = Instant.now().minus(Duration.ofMinutes(5));
        DisasterAlert first = pending(DAEGU_BUKGU, "지진", issuedAt);
        DisasterAlert second = pending(DAEGU_BUKGU, "지진", issuedAt);

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(second.getId()))
                .andExpect(jsonPath("$[1].id").value(first.getId()));
    }

    @Test
    void 지역이_없는_아이는_빈_목록() throws Exception {
        Child old = childRepository.save(new Child(guardian, "옛아이", null));
        String token = jwtIssuer.issueAccessToken(old.getId(), Role.CHILD);
        pending(DAEGU_BUKGU, "지진", Instant.now().minus(Duration.ofMinutes(5)));

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void 단건_내_지역_알림은_200() throws Exception {
        DisasterAlert alert = done(DAEGU_BUKGU, "낙하물", Instant.now().minus(Duration.ofMinutes(5)));

        mockMvc.perform(get(LIST + "/" + alert.getId()).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(alert.getId()))
                .andExpect(jsonPath("$.disasterType").value("낙하물"))
                .andExpect(jsonPath("$.emergencyStep").value("긴급재난"))
                .andExpect(jsonPath("$.issuedAt").isString())
                .andExpect(jsonPath("$.conversionStatus").value("DONE"))
                .andExpect(jsonPath("$.easyMessage").value("위에서 물건이 떨어질 수 있어요."))
                .andExpect(jsonPath("$.terms[0].word").value("낙하물"))
                .andExpect(jsonPath("$.originalMessage").value("원문 낙하물"));
    }

    @Test
    void 단건_8일_전_알림은_404_ALERT_NOT_FOUND() throws Exception {
        DisasterAlert alert = pending(DAEGU_BUKGU, "지진", Instant.now().minus(Duration.ofDays(8)));

        mockMvc.perform(get(LIST + "/" + alert.getId()).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ALERT_NOT_FOUND"));
    }

    @Test
    void 단건_7일이_되기_직전_알림은_200() throws Exception {
        DisasterAlert alert = pending(DAEGU_BUKGU, "지진", Instant.now().minus(Duration.ofDays(7).minusMinutes(1)));

        mockMvc.perform(get(LIST + "/" + alert.getId()).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(alert.getId()));
    }

    @Test
    void 단건_남의_지역_알림은_404_ALERT_NOT_FOUND() throws Exception {
        DisasterAlert alert = pending("부산광역시 북구", "지진", Instant.now().minus(Duration.ofMinutes(5)));

        mockMvc.perform(get(LIST + "/" + alert.getId()).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ALERT_NOT_FOUND"))
                .andExpect(jsonPath("$.detail").value("재난 알림을 찾을 수 없어요."));
    }

    @Test
    void 단건_없는_id는_404_ALERT_NOT_FOUND() throws Exception {
        mockMvc.perform(get(LIST + "/999999999").header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ALERT_NOT_FOUND"))
                .andExpect(jsonPath("$.detail").value("재난 알림을 찾을 수 없어요."));
    }

    @Test
    void 단건_지역이_없는_아이는_404() throws Exception {
        Child old = childRepository.save(new Child(guardian, "옛아이", null));
        String token = jwtIssuer.issueAccessToken(old.getId(), Role.CHILD);
        DisasterAlert alert = pending(DAEGU_BUKGU, "지진", Instant.now().minus(Duration.ofMinutes(5)));

        mockMvc.perform(get(LIST + "/" + alert.getId()).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ALERT_NOT_FOUND"));
    }

    @Test
    void 단건에_응답이_없으면_myReply는_null() throws Exception {
        DisasterAlert alert = done(DAEGU_BUKGU, "지진", Instant.now().minus(Duration.ofMinutes(5)));

        mockMvc.perform(get(LIST + "/" + alert.getId()).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(alert.getId()))
                .andExpect(jsonPath("$.easyMessage").value("위에서 물건이 떨어질 수 있어요."))
                .andExpect(jsonPath("$.alert").doesNotExist())
                .andExpect(jsonPath("$.myReply").value(org.hamcrest.Matchers.nullValue()));
    }

    @Test
    void 단건에_내_응답이_나온다() throws Exception {
        DisasterAlert alert = done(DAEGU_BUKGU, "지진", Instant.now().minus(Duration.ofMinutes(5)));
        alertReplyRepository.save(new AlertReply(
                child, alert, ReplyStatus.HELP, new ReplyLocation(35.8858, 128.5828, 25.0), Instant.now()));

        mockMvc.perform(get(LIST + "/" + alert.getId()).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(alert.getId()))
                .andExpect(jsonPath("$.myReply.alertId").value(alert.getId()))
                .andExpect(jsonPath("$.myReply.status").value("HELP"))
                .andExpect(jsonPath("$.myReply.location.latitude").value(35.8858))
                .andExpect(jsonPath("$.myReply.respondedAt").exists());
    }

    @Test
    void 단건에_다른_아이의_응답은_나오지_않는다() throws Exception {
        DisasterAlert alert = done(DAEGU_BUKGU, "지진", Instant.now().minus(Duration.ofMinutes(5)));
        Child other = childRepository.save(new Child(guardian, "이아이", DAEGU_BUKGU));
        alertReplyRepository.save(new AlertReply(other, alert, ReplyStatus.SAFE, null, Instant.now()));

        mockMvc.perform(get(LIST + "/" + alert.getId()).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myReply").value(org.hamcrest.Matchers.nullValue()));
    }

    @Test
    void 목록에는_myReply가_없다() throws Exception {
        DisasterAlert alert = done(DAEGU_BUKGU, "지진", Instant.now().minus(Duration.ofMinutes(5)));
        alertReplyRepository.save(new AlertReply(child, alert, ReplyStatus.SAFE, null, Instant.now()));

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(alert.getId()))
                .andExpect(jsonPath("$[0].myReply").doesNotExist());
    }

    @Test
    void 단건에_재난_종류에_맞는_행동_카드가_순서대로_나온다() throws Exception {
        DisasterAlert alert = done(DAEGU_BUKGU, "지진", Instant.now().minus(Duration.ofMinutes(5)));

        mockMvc.perform(get(LIST + "/" + alert.getId()).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actionCards.length()").value(4))
                .andExpect(jsonPath("$.actionCards[0].step").value(1))
                .andExpect(jsonPath("$.actionCards[0].text").value("책상 밑으로 들어가 다리를 잡아요"))
                .andExpect(jsonPath("$.actionCards[3].step").value(4))
                // 근거 원문과 출처는 검수용이라 아이 응답에 내보내지 않는다.
                .andExpect(jsonPath("$.actionCards[0].sourceQuote").doesNotExist())
                .andExpect(jsonPath("$.actionCards[0].sourceUrl").doesNotExist());
    }

    @Test
    void 단건_카드가_없는_재난_종류는_actionCards가_빈_배열() throws Exception {
        DisasterAlert alert = done(DAEGU_BUKGU, "기타", Instant.now().minus(Duration.ofMinutes(5)));

        mockMvc.perform(get(LIST + "/" + alert.getId()).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actionCards").isArray())
                .andExpect(jsonPath("$.actionCards.length()").value(0));
    }

    @Test
    void 목록에는_actionCards가_없다() throws Exception {
        DisasterAlert alert = done(DAEGU_BUKGU, "지진", Instant.now().minus(Duration.ofMinutes(5)));

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(alert.getId()))
                .andExpect(jsonPath("$[0].actionCards").doesNotExist());
    }

    @Test
    void 보호자_토큰은_403_FORBIDDEN() throws Exception {
        String token = jwtIssuer.issueAccessToken(guardian.getId(), Role.GUARDIAN);

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(get(LIST + "/1").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void 토큰이_없으면_401() throws Exception {
        mockMvc.perform(get(LIST)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(LIST + "/1")).andExpect(status().isUnauthorized());
    }

    @Test
    void 토큰의_아이가_없으면_401_UNAUTHORIZED() throws Exception {
        String token = jwtIssuer.issueAccessToken(999_999L, Role.CHILD);

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mockMvc.perform(get(LIST + "/1").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void 목록과_단건에_재알림_횟수와_마지막_재알림_시각이_있다() throws Exception {
        DisasterAlert alert = pending(DAEGU_BUKGU, "지진", Instant.now().minus(Duration.ofMinutes(5)));
        alertReminderRepository.save(new AlertReminder(alert, child));
        Instant t = Instant.now().truncatedTo(ChronoUnit.MICROS);
        alertReminderService.fire(alert.getId(), 1, t);

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].remindCount").value(1))
                .andExpect(jsonPath("$[0].lastRemindedAt").value(t.toString()));
        mockMvc.perform(get(LIST + "/" + alert.getId()).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.remindCount").value(1))
                .andExpect(jsonPath("$.lastRemindedAt").value(t.toString()));
    }

    @Test
    void 다른_아이의_재알림_값이_섞이지_않는다() throws Exception {
        Child other = childRepository.save(new Child(guardian, "이아이", DAEGU_BUKGU));
        DisasterAlert alert = pending(DAEGU_BUKGU, "지진", Instant.now().minus(Duration.ofMinutes(5)));
        alertReminderRepository.save(new AlertReminder(alert, child));
        alertReminderRepository.save(new AlertReminder(alert, other));
        alertReplyRepository.save(new AlertReply(child, alert, ReplyStatus.SAFE, null, Instant.now()));
        alertReminderService.fire(alert.getId(), 1, Instant.now());

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].remindCount").value(0))
                .andExpect(jsonPath("$[0].lastRemindedAt").value(nullValue()));
        mockMvc.perform(get(LIST + "/" + alert.getId()).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.remindCount").value(0))
                .andExpect(jsonPath("$.lastRemindedAt").value(nullValue()));
    }

    @Test
    void 아이_등록_이전에_발송된_알림은_목록과_단건에서_제외된다() throws Exception {
        Instant registeredAt = Instant.now().minus(Duration.ofMinutes(10)).truncatedTo(ChronoUnit.MICROS);
        Child newlyRegistered = registeredChild("신규아이", DAEGU_BUKGU, registeredAt);
        String token = jwtIssuer.issueAccessToken(newlyRegistered.getId(), Role.CHILD);

        DisasterAlert before = pending(DAEGU_BUKGU, "지진", registeredAt.minus(Duration.ofMinutes(30)));
        DisasterAlert atSameTime = pending(DAEGU_BUKGU, "호우", registeredAt);
        DisasterAlert after = pending(DAEGU_BUKGU, "태풍", registeredAt.plus(Duration.ofMinutes(5)));

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(after.getId()))
                .andExpect(jsonPath("$[1].id").value(atSameTime.getId()));

        mockMvc.perform(get(LIST + "/" + before.getId()).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ALERT_NOT_FOUND"));

        mockMvc.perform(get(LIST + "/" + atSameTime.getId()).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(atSameTime.getId()));
    }
}
