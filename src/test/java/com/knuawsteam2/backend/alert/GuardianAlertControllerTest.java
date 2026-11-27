package com.knuawsteam2.backend.alert;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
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
class GuardianAlertControllerTest {

    static final String DAEGU_BUKGU = "대구광역시 북구";
    static final String BUSAN_BUKGU = "부산광역시 북구";
    static final String LIST = "/api/guardians/me/alerts";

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
    Guardian other;
    String token;

    @BeforeEach
    void setUp() {
        guardian = guardianRepository.save(new Guardian("parent01", "encoded-password", "김보호"));
        other = guardianRepository.save(new Guardian("parent02", "encoded-password", "이보호"));
        token = jwtIssuer.issueAccessToken(guardian.getId(), Role.GUARDIAN);
    }

    Child child(Guardian owner, String name, String region) {
        return child(owner, name, region, Instant.now().minus(Duration.ofDays(10)));
    }

    Child child(Guardian owner, String name, String region, Instant createdAt) {
        Child saved = childRepository.save(
                new Child(guardianRepository.getReferenceById(owner.getId()), name, region));
        entityManager.flush();
        entityManager.createNativeQuery("UPDATE child SET created_at = :createdAt WHERE id = :id")
                .setParameter("createdAt", createdAt)
                .setParameter("id", saved.getId())
                .executeUpdate();
        entityManager.clear();
        guardian = guardianRepository.findById(guardian.getId()).orElseThrow();
        other = guardianRepository.findById(other.getId()).orElseThrow();
        return childRepository.findById(saved.getId()).orElseThrow();
    }

    DisasterAlert alert(String region, Instant issuedAt) {
        return disasterAlertRepository.save(new DisasterAlert(new DisasterMessage(
                "SN-" + serial.incrementAndGet(), "원문 지진", region, "긴급재난", "지진", issuedAt)));
    }

    Instant minutesAgo(long minutes) {
        return Instant.now().minus(Duration.ofMinutes(minutes));
    }

    @Test
    void 내_아이들의_응답이_알림별로_나온다() throws Exception {
        Child a = child(guardian, "김아이", DAEGU_BUKGU);
        Child b = child(guardian, "이아이", DAEGU_BUKGU);
        child(guardian, "옛아이", null);
        DisasterAlert alert = alert(DAEGU_BUKGU, minutesAgo(5));
        alertReplyRepository.save(new AlertReply(
                a, alert, ReplyStatus.HELP, new ReplyLocation(35.8858, 128.5828, 25.0), Instant.now()));

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(alert.getId()))
                .andExpect(jsonPath("$[0].disasterType").value("지진"))
                .andExpect(jsonPath("$[0].emergencyStep").value("긴급재난"))
                .andExpect(jsonPath("$[0].originalMessage").value("원문 지진"))
                .andExpect(jsonPath("$[0].issuedAt").isString())
                .andExpect(jsonPath("$[0].children.length()").value(2))
                .andExpect(jsonPath("$[0].children[0].childId").value(a.getId()))
                .andExpect(jsonPath("$[0].children[0].childName").value("김아이"))
                .andExpect(jsonPath("$[0].children[0].reply.alertId").value(alert.getId()))
                .andExpect(jsonPath("$[0].children[0].reply.status").value("HELP"))
                .andExpect(jsonPath("$[0].children[0].reply.location.latitude").value(35.8858))
                .andExpect(jsonPath("$[0].children[0].reply.respondedAt").isString())
                .andExpect(jsonPath("$[0].children[1].childId").value(b.getId()))
                .andExpect(jsonPath("$[0].children[1].reply").value(nullValue()));
    }

    @Test
    void 다른_보호자의_아이와_응답은_없다() throws Exception {
        Child a = child(guardian, "김아이", DAEGU_BUKGU);
        Child d = child(other, "박아이", DAEGU_BUKGU);
        DisasterAlert alert = alert(DAEGU_BUKGU, minutesAgo(5));
        alertReplyRepository.save(new AlertReply(d, alert, ReplyStatus.SAFE, null, Instant.now()));

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].children.length()").value(1))
                .andExpect(jsonPath("$[0].children[0].childId").value(a.getId()))
                .andExpect(jsonPath("$[0].children[*].childId", not(hasItem(d.getId().intValue()))))
                .andExpect(jsonPath("$[0].children[0].reply").value(nullValue()));
    }

    @Test
    void 지역이_없는_아이만_있으면_빈_목록() throws Exception {
        child(guardian, "옛아이", null);
        alert(DAEGU_BUKGU, minutesAgo(5));

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void 아이가_없으면_빈_목록() throws Exception {
        alert(DAEGU_BUKGU, minutesAgo(5));

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void 지역이_안_맞는_아이는_그_알림에_없다() throws Exception {
        child(guardian, "김아이", DAEGU_BUKGU);
        Child b = child(guardian, "이아이", BUSAN_BUKGU);
        alert(BUSAN_BUKGU, minutesAgo(5));

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].children.length()").value(1))
                .andExpect(jsonPath("$[0].children[0].childId").value(b.getId()));
    }

    @Test
    void 일주일이_지난_알림과_내_아이_지역_밖_알림은_빠진다() throws Exception {
        child(guardian, "김아이", DAEGU_BUKGU);
        alert(DAEGU_BUKGU, Instant.now().minus(Duration.ofDays(8)));
        alert("서울특별시 강남구", minutesAgo(5));

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void 최신순으로_최대_스무_건() throws Exception {
        child(guardian, "김아이", DAEGU_BUKGU);
        DisasterAlert newest = null;
        for (int i = 0; i < 21; i++) {
            newest = alert(DAEGU_BUKGU, minutesAgo(100 - i));
        }

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(20))
                .andExpect(jsonPath("$[0].id").value(newest.getId()));
    }

    @Test
    void 아이_토큰은_403_FORBIDDEN() throws Exception {
        Child a = child(guardian, "김아이", DAEGU_BUKGU);
        String childToken = jwtIssuer.issueAccessToken(a.getId(), Role.CHILD);

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void 토큰이_없으면_401() throws Exception {
        mockMvc.perform(get(LIST)).andExpect(status().isUnauthorized());
    }

    @Test
    void 토큰의_보호자가_없으면_401_UNAUTHORIZED() throws Exception {
        String ghost = jwtIssuer.issueAccessToken(999_999L, Role.GUARDIAN);

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + ghost))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void 재알림_전_후와_응답_뒤의_상태가_필드로_구분된다() throws Exception {
        Child before = child(guardian, "전아이", DAEGU_BUKGU);
        Child silent = child(guardian, "무응답아이", DAEGU_BUKGU);
        Child replied = child(guardian, "응답아이", DAEGU_BUKGU);
        DisasterAlert alert = alert(DAEGU_BUKGU, minutesAgo(5));
        alertReminderRepository.save(new AlertReminder(alert, silent));
        alertReminderRepository.save(new AlertReminder(alert, replied));
        alertReplyRepository.save(new AlertReply(replied, alert, ReplyStatus.SAFE, null, Instant.now()));
        Instant t = Instant.now().truncatedTo(ChronoUnit.MICROS);
        alertReminderService.fire(alert.getId(), 1, t);
        // 발화 뒤에 줄을 만들어 같은 알림 안에서 아직 재알림 전인 아이를 둔다.
        alertReminderRepository.save(new AlertReminder(alert, before));

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].children[?(@.childId==" + before.getId() + ")].remindCount").value(0))
                .andExpect(jsonPath("$[0].children[?(@.childId==" + before.getId() + ")].noResponseSince")
                        .value(contains(nullValue())))
                .andExpect(jsonPath("$[0].children[?(@.childId==" + before.getId() + ")].lastRemindedAt")
                        .value(contains(nullValue())))
                .andExpect(jsonPath("$[0].children[?(@.childId==" + before.getId() + ")].reply").value(contains(nullValue())))
                .andExpect(jsonPath("$[0].children[?(@.childId==" + silent.getId() + ")].remindCount").value(1))
                .andExpect(jsonPath("$[0].children[?(@.childId==" + silent.getId() + ")].noResponseSince")
                        .value(t.toString()))
                // 한 번만 재알림했으면 첫 재알림 시각과 마지막 재알림 시각이 같다.
                .andExpect(jsonPath("$[0].children[?(@.childId==" + silent.getId() + ")].lastRemindedAt")
                        .value(t.toString()))
                .andExpect(jsonPath("$[0].children[?(@.childId==" + silent.getId() + ")].reply").value(contains(nullValue())))
                .andExpect(jsonPath("$[0].children[?(@.childId==" + replied.getId() + ")].reply.status").value("SAFE"))
                .andExpect(jsonPath("$[0].children[?(@.childId==" + replied.getId() + ")].remindCount").value(0))
                .andExpect(jsonPath("$[0].children[?(@.childId==" + replied.getId() + ")].noResponseSince")
                        .value(contains(nullValue())))
                .andExpect(jsonPath("$[0].children[?(@.childId==" + replied.getId() + ")].lastRemindedAt")
                        .value(contains(nullValue())));
    }

    @Test
    void 재알림_뒤에_응답한_아이는_reply와_noResponseSince가_함께_나온다() throws Exception {
        Child child = child(guardian, "늦게응답아이", DAEGU_BUKGU);
        DisasterAlert alert = alert(DAEGU_BUKGU, minutesAgo(5));
        alertReminderRepository.save(new AlertReminder(alert, child));
        Instant t = Instant.now().truncatedTo(ChronoUnit.MICROS);
        alertReminderService.fire(alert.getId(), 1, t);
        alertReplyRepository.save(new AlertReply(child, alert, ReplyStatus.SAFE, null, Instant.now()));

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].children[0].childId").value(child.getId()))
                .andExpect(jsonPath("$[0].children[0].reply.status").value("SAFE"))
                .andExpect(jsonPath("$[0].children[0].remindCount").value(1))
                .andExpect(jsonPath("$[0].children[0].noResponseSince").value(t.toString()))
                .andExpect(jsonPath("$[0].children[0].lastRemindedAt").value(t.toString()));
    }

    @Test
    void 두_번_재알림하면_lastRemindedAt은_두_번째_시각이고_응답_뒤에도_그대로다() throws Exception {
        Child child = child(guardian, "두번아이", DAEGU_BUKGU);
        DisasterAlert alert = alert(DAEGU_BUKGU, minutesAgo(10));
        alertReminderRepository.save(new AlertReminder(alert, child));
        Instant first = Instant.now().minus(Duration.ofMinutes(3)).truncatedTo(ChronoUnit.MICROS);
        Instant second = Instant.now().truncatedTo(ChronoUnit.MICROS);
        alertReminderService.fire(alert.getId(), 1, first);
        alertReminderService.fire(alert.getId(), 2, second);

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].children[0].reply").value(nullValue()))
                .andExpect(jsonPath("$[0].children[0].remindCount").value(2))
                .andExpect(jsonPath("$[0].children[0].noResponseSince").value(first.toString()))
                .andExpect(jsonPath("$[0].children[0].lastRemindedAt").value(second.toString()));

        alertReplyRepository.save(new AlertReply(child, alert, ReplyStatus.SAFE, null, Instant.now()));

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].children[0].reply.status").value("SAFE"))
                .andExpect(jsonPath("$[0].children[0].remindCount").value(2))
                .andExpect(jsonPath("$[0].children[0].noResponseSince").value(first.toString()))
                .andExpect(jsonPath("$[0].children[0].lastRemindedAt").value(second.toString()));
    }

    @Test
    void 대상_줄이_없는_아이는_0과_null이다() throws Exception {
        Child late = child(guardian, "늦은아이", DAEGU_BUKGU);
        alert(DAEGU_BUKGU, minutesAgo(5));

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].children[0].childId").value(late.getId()))
                .andExpect(jsonPath("$[0].children[0].remindCount").value(0))
                .andExpect(jsonPath("$[0].children[0].noResponseSince").value(nullValue()))
                .andExpect(jsonPath("$[0].children[0].lastRemindedAt").value(nullValue()));
    }

    @Test
    void 아이_등록_이전에_발송된_알림은_목록에_없다() throws Exception {
        Instant registeredAt = Instant.now().minus(Duration.ofMinutes(10)).truncatedTo(ChronoUnit.MICROS);
        child(guardian, "신규아이", DAEGU_BUKGU, registeredAt);
        alert(DAEGU_BUKGU, registeredAt.minus(Duration.ofMinutes(30)));

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void 기존_아이와_새_아이가_함께_있으면_알림마다_발송_전_등록된_아이만_children에_담긴다() throws Exception {
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        Child older = child(guardian, "기존아이", DAEGU_BUKGU, now.minus(Duration.ofHours(2)));
        Child newer = child(guardian, "신규아이", DAEGU_BUKGU, now.minus(Duration.ofMinutes(20)));

        DisasterAlert beforeBoth = alert(DAEGU_BUKGU, now.minus(Duration.ofHours(3)));
        DisasterAlert onlyOlder = alert(DAEGU_BUKGU, now.minus(Duration.ofHours(1)));
        DisasterAlert atNewerRegistration = alert(DAEGU_BUKGU, now.minus(Duration.ofMinutes(20)));
        DisasterAlert forBoth = alert(DAEGU_BUKGU, now.minus(Duration.ofMinutes(5)));

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[*].id", not(hasItem(beforeBoth.getId().intValue()))))
                .andExpect(jsonPath("$[0].id").value(forBoth.getId()))
                .andExpect(jsonPath("$[0].children[*].childId", contains(older.getId().intValue(), newer.getId().intValue())))
                .andExpect(jsonPath("$[1].id").value(atNewerRegistration.getId()))
                .andExpect(jsonPath("$[1].children[*].childId", contains(older.getId().intValue(), newer.getId().intValue())))
                .andExpect(jsonPath("$[2].id").value(onlyOlder.getId()))
                .andExpect(jsonPath("$[2].children[*].childId", contains(older.getId().intValue())));
    }

    @Test
    void 등록_이전_알림을_제외한_뒤_최대_스무_건이_적용된다() throws Exception {
        Instant registeredAt = Instant.now().minus(Duration.ofHours(2)).truncatedTo(ChronoUnit.MICROS);
        child(guardian, "기존아이", DAEGU_BUKGU, registeredAt);
        child(guardian, "신규아이", BUSAN_BUKGU, registeredAt.plus(Duration.ofHours(1)));
        // 조회 하한 안에 있지만 부산 아이 등록 전인 알림이 유효한 대구 알림보다 최신이다.
        alert(BUSAN_BUKGU, registeredAt.plus(Duration.ofMinutes(50)));
        alert(DAEGU_BUKGU, registeredAt);
        DisasterAlert oldestValid = alert(DAEGU_BUKGU, registeredAt.plus(Duration.ofMinutes(1)));
        for (int i = 2; i < 20; i++) {
            alert(DAEGU_BUKGU, registeredAt.plus(Duration.ofMinutes(i)));
        }
        DisasterAlert newestValid = alert(DAEGU_BUKGU, registeredAt.plus(Duration.ofMinutes(20)));

        mockMvc.perform(get(LIST).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(20))
                .andExpect(jsonPath("$[0].id").value(newestValid.getId()))
                .andExpect(jsonPath("$[19].id").value(oldestValid.getId()));
    }
}
