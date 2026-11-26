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
                        .content(subscriptionJson(ENDPOINT_1, "p256dh-child-1", "auth-child-1")))
                .andExpect(status().isNoContent());

        mockMvc.perform(put("/api/push/subscriptions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(subscriptionJson(ENDPOINT_2, "p256dh-child-2", "auth-child-2")))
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
                        .content(subscriptionJson(ENDPOINT_1, "old-p256dh", "old-auth")))
                .andExpect(status().isNoContent());

        mockMvc.perform(put("/api/push/subscriptions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(subscriptionJson(ENDPOINT_1, "new-p256dh", "new-auth")))
                .andExpect(status().isNoContent());

        assertThat(pushSubscriptionRepository.count()).isEqualTo(1);
        assertThat(pushSubscriptionRepository.findAllByChildIdOrderByIdAsc(child.getId())).isEmpty();
        PushSubscription saved = pushSubscriptionRepository.findByEndpoint(ENDPOINT_1).orElseThrow();
        assertThat(saved.getChild()).isNull();
        assertThat(saved.getGuardian().getId()).isEqualTo(guardian.getId());
        assertThat(saved.getP256dh()).isEqualTo("new-p256dh");
        assertThat(saved.getAuth()).isEqualTo("new-auth");
    }

    @Test
    void 본인_구독은_지울_수_있고_남의_구독은_지워지지_않는다() throws Exception {
        mockMvc.perform(put("/api/push/subscriptions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(subscriptionJson(ENDPOINT_1, "p256dh-1", "auth-1")))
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
                        .content(subscriptionJson(ENDPOINT_1, "p256dh", "auth")))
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
                        .content(subscriptionJson(ENDPOINT_1, "p256dh", "auth")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void 존재하지_않는_사용자의_토큰으로_구독을_저장하면_401이다() throws Exception {
        String ghostToken = jwtIssuer.issueAccessToken(999999999L, Role.CHILD);

        mockMvc.perform(put("/api/push/subscriptions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ghostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(subscriptionJson(ENDPOINT_1, "p256dh", "auth")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void endpoint가_https가_아니거나_키가_비면_400이다() throws Exception {
        mockMvc.perform(put("/api/push/subscriptions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(subscriptionJson("http://insecure.example.com/push", "p256dh", "auth")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        mockMvc.perform(put("/api/push/subscriptions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"endpoint\": \"" + ENDPOINT_1 + "\", \"keys\": {\"p256dh\": \"\", \"auth\": \"\"}}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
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
