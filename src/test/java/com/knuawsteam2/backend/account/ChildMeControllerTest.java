package com.knuawsteam2.backend.account;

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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class ChildMeControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtIssuer jwtIssuer;

    @Autowired
    GuardianRepository guardianRepository;

    @Autowired
    ChildRepository childRepository;

    @Test
    void 아이_토큰으로_내_이름과_지역을_받는다() throws Exception {
        Guardian guardian = guardianRepository.save(new Guardian("parent01", "encoded-password", "김보호"));
        Child child = childRepository.save(new Child(guardian, "김아이", "대구광역시 북구"));
        String token = jwtIssuer.issueAccessToken(child.getId(), Role.CHILD);

        mockMvc.perform(get("/api/children/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(child.getId()))
                .andExpect(jsonPath("$.name").value("김아이"))
                .andExpect(jsonPath("$.regionName").value("대구광역시 북구"))
                .andExpect(jsonPath("$.linkCode").doesNotExist());
    }

    @Test
    void 보호자_토큰이면_403_FORBIDDEN() throws Exception {
        String token = jwtIssuer.issueAccessToken(1L, Role.GUARDIAN);

        mockMvc.perform(get("/api/children/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void 토큰의_아이가_없으면_401_UNAUTHORIZED() throws Exception {
        String token = jwtIssuer.issueAccessToken(999_999L, Role.CHILD);

        mockMvc.perform(get("/api/children/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }
}
