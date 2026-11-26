package com.knuawsteam2.backend.alert;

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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@TestPropertySource(properties = "alert.voice.provider=none")
@Transactional
class ChildAlertVoiceUnavailableTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtIssuer jwtIssuer;

    @Autowired
    GuardianRepository guardianRepository;

    @Autowired
    ChildRepository childRepository;

    String token() {
        Guardian guardian = guardianRepository.save(new Guardian("parent02", "encoded-password", "김보호"));
        Child child = childRepository.save(new Child(guardian, "김아이", "대구광역시 북구"));
        return jwtIssuer.issueAccessToken(child.getId(), Role.CHILD);
    }

    @Test
    void 합성기가_없으면_503_VOICE_UNAVAILABLE() throws Exception {
        mockMvc.perform(get("/api/children/me/alerts/1/voice").header(HttpHeaders.AUTHORIZATION, "Bearer " + token()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("VOICE_UNAVAILABLE"))
                .andExpect(jsonPath("$.detail").value("지금은 소리로 읽어 줄 수 없어요."));
    }

    @Test
    void Accept가_audio_mpeg여도_503은_JSON_code로_나간다() throws Exception {
        mockMvc.perform(get("/api/children/me/alerts/1/voice").header(HttpHeaders.AUTHORIZATION, "Bearer " + token())
                        .header(HttpHeaders.ACCEPT, "audio/mpeg"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("VOICE_UNAVAILABLE"));
    }

    @Test
    void 합성기가_없어도_없는_아이의_토큰은_401() throws Exception {
        String token = jwtIssuer.issueAccessToken(999_999L, Role.CHILD);

        mockMvc.perform(get("/api/children/me/alerts/1/voice").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }
}
