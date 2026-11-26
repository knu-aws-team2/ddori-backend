package com.knuawsteam2.backend.push;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.account.Admin;
import com.knuawsteam2.backend.account.AdminRepository;
import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.account.Guardian;
import com.knuawsteam2.backend.account.GuardianRepository;
import com.knuawsteam2.backend.global.security.JwtIssuer;
import com.knuawsteam2.backend.global.security.Role;
import java.util.Arrays;
import java.util.Base64;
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

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PushControllerTest {

    static final String ENDPOINT_1 = "https://fcm.googleapis.com/fcm/send/sub-device-1";
    static final String ENDPOINT_2 = "https://web.push.apple.com/sub-device-2";
    static final String P256DH_1 = p256dh(1);
    static final String P256DH_2 = p256dh(2);
    static final String AUTH_1 = auth(1);
    static final String AUTH_2 = auth(2);

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtIssuer jwtIssuer;

    @Autowired
    GuardianRepository guardianRepository;

    @Autowired
    ChildRepository childRepository;

    @Autowired
    AdminRepository adminRepository;

    @Autowired
    PushSubscriptionRepository pushSubscriptionRepository;

    Guardian guardian;
    Child child;
    String guardianToken;
    String childToken;
    String adminToken;

    @BeforeEach
    void setUp() {
        guardian = guardianRepository.save(new Guardian("push-guardian", "encoded-password", "김보호"));
        child = childRepository.save(new Child(guardian, "김아이", "대구광역시 북구"));
        guardianToken = jwtIssuer.issueAccessToken(guardian.getId(), Role.GUARDIAN);
        childToken = jwtIssuer.issueAccessToken(child.getId(), Role.CHILD);
        Admin admin = adminRepository.findByLoginId("testadmin").orElseThrow();
        adminToken = jwtIssuer.issueAccessToken(admin.getId(), Role.ADMIN);
    }

    @AfterEach
    void cleanUp() {
        pushSubscriptionRepository.deleteAll();
        childRepository.deleteAll();
        guardianRepository.deleteAll();
    }

    @Test
    void VAPID_키가_없으면_공개키_조회는_503이다() throws Exception {
        mockMvc.perform(get("/api/push/public-key")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("PUSH_UNAVAILABLE"));
    }

    @Test
    void 아이와_보호자는_구독을_저장하고_여러_기기를_등록할_수_있다() throws Exception {
        mockMvc.perform(put("/api/push/subscriptions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(subscriptionJson(ENDPOINT_1, P256DH_1, AUTH_1)))
                .andExpect(status().isNoContent());

        mockMvc.perform(put("/api/push/subscriptions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(subscriptionJson(ENDPOINT_2, P256DH_2, AUTH_2)))
                .andExpect(status().isNoContent());

        assertThat(pushSubscriptionRepository.findAllByChildIdOrderByIdAsc(child.getId()))
                .hasSize(2)
                .extracting(PushSubscription::getEndpoint)
                .containsExactly(ENDPOINT_1, ENDPOINT_2);
    }

    @Test
    void 같은_endpoint로_다시_등록하면_주인과_키를_덮어쓴다() throws Exception {
        mockMvc.perform(put("/api/push/subscriptions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(subscriptionJson(ENDPOINT_1, P256DH_1, AUTH_1)))
                .andExpect(status().isNoContent());

        mockMvc.perform(put("/api/push/subscriptions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(subscriptionJson(ENDPOINT_1, P256DH_2, AUTH_2)))
                .andExpect(status().isNoContent());

        assertThat(pushSubscriptionRepository.count()).isEqualTo(1);
        assertThat(pushSubscriptionRepository.findAllByChildIdOrderByIdAsc(child.getId())).isEmpty();
        PushSubscription saved = pushSubscriptionRepository.findByEndpoint(ENDPOINT_1).orElseThrow();
        assertThat(saved.getChild()).isNull();
        assertThat(saved.getGuardian().getId()).isEqualTo(guardian.getId());
        assertThat(saved.getP256dh()).isEqualTo(P256DH_2);
        assertThat(saved.getAuth()).isEqualTo(AUTH_2);
    }

    @Test
    void 본인_구독은_지울_수_있고_남의_구독은_지워지지_않는다() throws Exception {
        mockMvc.perform(put("/api/push/subscriptions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(subscriptionJson(ENDPOINT_1, P256DH_1, AUTH_1)))
                .andExpect(status().isNoContent());

        // 보호자 토큰으로 아이의 endpoint 삭제 시도 -> 204지만 아이 구독은 남는다.
        mockMvc.perform(delete("/api/push/subscriptions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"endpoint\": \"" + ENDPOINT_1 + "\"}"))
                .andExpect(status().isNoContent());
        assertThat(pushSubscriptionRepository.findByEndpoint(ENDPOINT_1)).isPresent();

        // 아이 본인 토큰으로 삭제 -> 지워진다.
        mockMvc.perform(delete("/api/push/subscriptions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"endpoint\": \"" + ENDPOINT_1 + "\"}"))
                .andExpect(status().isNoContent());
        assertThat(pushSubscriptionRepository.findByEndpoint(ENDPOINT_1)).isEmpty();
    }

    @Test
    void 관리자_토큰은_모든_푸시_API에서_403이다() throws Exception {
        mockMvc.perform(get("/api/push/public-key")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(put("/api/push/subscriptions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(subscriptionJson(ENDPOINT_1, P256DH_1, AUTH_1)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(delete("/api/push/subscriptions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"endpoint\": \"" + ENDPOINT_1 + "\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void 토큰_없이_부르면_401이다() throws Exception {
        mockMvc.perform(get("/api/push/public-key"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(put("/api/push/subscriptions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(subscriptionJson(ENDPOINT_1, P256DH_1, AUTH_1)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void 존재하지_않는_사용자의_토큰으로_구독을_저장하면_401이다() throws Exception {
        String ghostToken = jwtIssuer.issueAccessToken(999999999L, Role.CHILD);

        mockMvc.perform(put("/api/push/subscriptions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ghostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(subscriptionJson(ENDPOINT_1, P256DH_1, AUTH_1)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void endpoint가_https가_아니거나_키가_비면_400이다() throws Exception {
        mockMvc.perform(put("/api/push/subscriptions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(subscriptionJson("http://insecure.example.com/push", P256DH_1, AUTH_1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        mockMvc.perform(put("/api/push/subscriptions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"endpoint\": \"" + ENDPOINT_1 + "\", \"keys\": {\"p256dh\": \"\", \"auth\": \"\"}}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    void 구독_키_형식이_틀리면_400이고_저장하지_않는다() throws Exception {
        // 길이가 맞지 않는 p256dh
        mockMvc.perform(put("/api/push/subscriptions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(subscriptionJson(ENDPOINT_1, "abc", AUTH_1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        // 0x04로 시작하지 않는 65바이트 p256dh
        byte[] compressed = new byte[65];
        compressed[0] = 0x02;
        mockMvc.perform(put("/api/push/subscriptions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(subscriptionJson(ENDPOINT_1,
                                Base64.getUrlEncoder().withoutPadding().encodeToString(compressed), AUTH_1)))
                .andExpect(status().isBadRequest());

        // 16바이트가 아닌 auth, Base64가 아닌 auth
        mockMvc.perform(put("/api/push/subscriptions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(subscriptionJson(ENDPOINT_1, P256DH_1, "x")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/push/subscriptions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(subscriptionJson(ENDPOINT_1, P256DH_1, "not base64!!")))
                .andExpect(status().isBadRequest());

        assertThat(pushSubscriptionRepository.count()).isZero();
    }

    @Test
    void 표준_Base64로_보낸_키도_받는다() throws Exception {
        byte[] secret = new byte[16];
        Arrays.fill(secret, (byte) 0xFB);
        mockMvc.perform(put("/api/push/subscriptions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(subscriptionJson(ENDPOINT_1, P256DH_1, Base64.getEncoder().encodeToString(secret))))
                .andExpect(status().isNoContent());
    }

    private static String p256dh(int seed) {
        byte[] key = new byte[65];
        Arrays.fill(key, (byte) seed);
        key[0] = 0x04;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(key);
    }

    private static String auth(int seed) {
        byte[] secret = new byte[16];
        Arrays.fill(secret, (byte) seed);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(secret);
    }

    private static String subscriptionJson(String endpoint, String p256dh, String auth) {
        return """
                {
                  "endpoint": "%s",
                  "keys": {
                    "p256dh": "%s",
                    "auth": "%s"
                  }
                }
                """.formatted(endpoint, p256dh, auth);
    }
}
