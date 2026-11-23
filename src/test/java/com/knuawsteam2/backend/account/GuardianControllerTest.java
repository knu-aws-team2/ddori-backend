package com.knuawsteam2.backend.account;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.global.security.JwtIssuer;
import com.knuawsteam2.backend.global.security.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class GuardianControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtIssuer jwtIssuer;

    @Test
    void 가입하고_로그인해서_받은_토큰으로_내_정보를_조회한다() throws Exception {
        mockMvc.perform(post("/api/auth/guardian/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"loginId": "parent01", "password": "password123", "name": "김보호"}
                                """))
                .andExpect(status().isCreated());

        String loginResponse = mockMvc.perform(post("/api/auth/guardian/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"loginId": "parent01", "password": "password123"}
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String accessToken = JsonPath.read(loginResponse, "$.accessToken");

        mockMvc.perform(get("/api/guardians/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.loginId").value("parent01"))
                .andExpect(jsonPath("$.name").value("김보호"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void 토큰은_유효한데_보호자가_없으면_401과_UNAUTHORIZED를_돌려준다() throws Exception {
        String tokenForMissingGuardian = jwtIssuer.issueAccessToken(999_999L, Role.GUARDIAN);

        mockMvc.perform(get("/api/guardians/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenForMissingGuardian))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }
}
