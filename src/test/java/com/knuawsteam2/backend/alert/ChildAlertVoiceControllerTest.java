package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class ChildAlertVoiceControllerTest {

    static final String DAEGU_BUKGU = "대구광역시 북구";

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
    FakeVoiceSynthesizer fake;

    static final AtomicInteger SEQ = new AtomicInteger();
    // 합성 결과는 문장 해시로 메모리에 기억되므로 테스트마다 다른 문장을 쓴다.
    String easy;
    Guardian guardian;
    Child child;
    String childToken;

    @BeforeEach
    void setUp() {
        fake.reset();
        easy = "위에서 물건이 떨어질 수 있어요. " + SEQ.incrementAndGet();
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

    DisasterAlert alert(String region, String type, Instant issuedAt) {
        return new DisasterAlert(new DisasterMessage(
                "SN-V-" + SEQ.incrementAndGet(), "원문 " + type, region, "긴급재난", type, issuedAt));
    }

    DisasterAlert pending(String region, String type, Instant issuedAt) {
        return disasterAlertRepository.save(alert(region, type, issuedAt));
    }

    DisasterAlert done(String region, String type, Instant issuedAt) {
        DisasterAlert a = alert(region, type, issuedAt);
        a.completeConversion(new EasyMessage(easy, List.of(new Term("낙하물", "위에서 떨어지는 물건"))), "test");
        return disasterAlertRepository.save(a);
    }

    DisasterAlert failed(String region, String type, Instant issuedAt) {
        DisasterAlert a = alert(region, type, issuedAt);
        a.failConversion();
        return disasterAlertRepository.save(a);
    }

    static String url(DisasterAlert a) {
        return "/api/children/me/alerts/" + a.getId() + "/voice";
    }

    Instant recent() {
        return Instant.now().minus(Duration.ofMinutes(5));
    }

    @Test
    void 변환이_끝난_알림은_쉬운_말_음성을_audio_mpeg로_돌려준다() throws Exception {
        DisasterAlert a = done(DAEGU_BUKGU, "낙하물", recent());

        MvcResult result = mockMvc.perform(get(url(a)).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "audio/mpeg"))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andReturn();

        assertThat(result.getResponse().getContentAsByteArray()).isEqualTo(FakeVoiceSynthesizer.AUDIO);
        assertThat(fake.lastText()).isEqualTo(easy);
    }

    @Test
    void Accept가_audio_mpeg여도_정상_응답은_200() throws Exception {
        DisasterAlert a = done(DAEGU_BUKGU, "낙하물", recent());

        mockMvc.perform(get(url(a)).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .header(HttpHeaders.ACCEPT, "audio/mpeg"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "audio/mpeg"));
    }

    @Test
    void 변환_대기_알림은_기본_문장을_읽는다() throws Exception {
        DisasterAlert a = pending(DAEGU_BUKGU, "지진", recent());

        mockMvc.perform(get(url(a)).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk());

        assertThat(fake.lastText()).isEqualTo(FallbackSentences.of("지진"));
    }

    @Test
    void 변환_실패_알림은_기본_문장을_읽는다() throws Exception {
        DisasterAlert a = failed(DAEGU_BUKGU, "호우", recent());

        mockMvc.perform(get(url(a)).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk());

        assertThat(fake.lastText()).isEqualTo(FallbackSentences.of("호우"));
    }

    @Test
    void 남의_지역_알림은_404_ALERT_NOT_FOUND이고_합성하지_않는다() throws Exception {
        DisasterAlert a = done("부산광역시 북구", "지진", recent());

        mockMvc.perform(get(url(a)).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ALERT_NOT_FOUND"));

        assertThat(fake.calls()).isZero();
    }

    @Test
    void 팔일_전_알림은_404이고_합성하지_않는다() throws Exception {
        DisasterAlert a = done(DAEGU_BUKGU, "지진", Instant.now().minus(Duration.ofDays(8)));

        mockMvc.perform(get(url(a)).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ALERT_NOT_FOUND"));

        assertThat(fake.calls()).isZero();
    }

    @Test
    void 아이_등록_이전에_발송된_알림은_404이고_합성하지_않는다() throws Exception {
        Child newlyRegistered = childRepository.save(new Child(guardian, "신규아이", DAEGU_BUKGU));
        String token = jwtIssuer.issueAccessToken(newlyRegistered.getId(), Role.CHILD);
        DisasterAlert a = done(DAEGU_BUKGU, "지진", Instant.now().minus(Duration.ofMinutes(30)));

        mockMvc.perform(get(url(a)).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ALERT_NOT_FOUND"));

        assertThat(fake.calls()).isZero();
    }

    @Test
    void 없는_id는_404이고_합성하지_않는다() throws Exception {
        mockMvc.perform(get("/api/children/me/alerts/999999999/voice")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ALERT_NOT_FOUND"));

        assertThat(fake.calls()).isZero();
    }

    @Test
    void 지역이_없는_아이는_404이고_합성하지_않는다() throws Exception {
        Child old = childRepository.save(new Child(guardian, "옛아이", null));
        String token = jwtIssuer.issueAccessToken(old.getId(), Role.CHILD);
        DisasterAlert a = done(DAEGU_BUKGU, "지진", recent());

        mockMvc.perform(get(url(a)).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ALERT_NOT_FOUND"));

        assertThat(fake.calls()).isZero();
    }

    @Test
    void 토큰이_없으면_401() throws Exception {
        mockMvc.perform(get("/api/children/me/alerts/1/voice")).andExpect(status().isUnauthorized());
    }

    @Test
    void 보호자_토큰은_403_FORBIDDEN() throws Exception {
        String token = jwtIssuer.issueAccessToken(guardian.getId(), Role.GUARDIAN);

        mockMvc.perform(get("/api/children/me/alerts/1/voice").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void 합성이_실패하면_502_VOICE_SYNTHESIS_FAILED() throws Exception {
        DisasterAlert a = done(DAEGU_BUKGU, "낙하물", recent());
        fake.failNext();

        mockMvc.perform(get(url(a)).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("VOICE_SYNTHESIS_FAILED"))
                .andExpect(jsonPath("$.detail").value("지금은 소리로 읽어 줄 수 없어요. 잠시 후 다시 눌러 봐요."));
    }

    @Test
    void Accept가_audio_mpeg여도_502는_JSON_code로_나간다() throws Exception {
        DisasterAlert a = done(DAEGU_BUKGU, "낙하물", recent());
        fake.failNext();

        mockMvc.perform(get(url(a)).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .header(HttpHeaders.ACCEPT, "audio/mpeg"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("VOICE_SYNTHESIS_FAILED"));
    }

    @Test
    void Accept가_audio_mpeg여도_404는_JSON_code로_나간다() throws Exception {
        mockMvc.perform(get("/api/children/me/alerts/999999999/voice")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .header(HttpHeaders.ACCEPT, "audio/mpeg"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ALERT_NOT_FOUND"));
    }
}
