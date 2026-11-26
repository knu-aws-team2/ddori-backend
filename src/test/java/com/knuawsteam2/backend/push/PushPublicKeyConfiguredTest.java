package com.knuawsteam2.backend.push;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.global.security.JwtIssuer;
import com.knuawsteam2.backend.global.security.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@TestPropertySource(properties = {
        "push.vapid.public-key=test-public-key-value",
        "push.vapid.private-key=test-private-key-value",
        "push.vapid.subject=mailto:push@example.com"
})
class PushPublicKeyConfiguredTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtIssuer jwtIssuer;

    // 형식상 더미 VAPID 문자열이라 실제 키 파싱만 건너뛰고 컨트롤러 공개키 응답을 확인한다.
    @MockitoBean
    WebPushClient webPushClient;

    @Test
    void VAPID_키가_설정되어_있으면_공개키를_돌려준다() throws Exception {
        String childToken = jwtIssuer.issueAccessToken(1L, Role.CHILD);
        String guardianToken = jwtIssuer.issueAccessToken(1L, Role.GUARDIAN);

        mockMvc.perform(get("/api/push/public-key")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicKey").value("test-public-key-value"));

        mockMvc.perform(get("/api/push/public-key")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicKey").value("test-public-key-value"));
    }
}
