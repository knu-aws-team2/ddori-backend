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
class ChildAuthControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtIssuer jwtIssuer;

    @Autowired
    GuardianRepository guardianRepository;

    @Test
    void 보호자가_받은_코드로_아이가_로그인하고_아이_토큰으로는_보호자_API를_쓸_수_없다() throws Exception {
        Guardian guardian = guardianRepository.save(new Guardian("parent01", "encoded-password", "김보호"));
        String guardianToken = jwtIssuer.issueAccessToken(guardian.getId(), Role.GUARDIAN);

        // 1. 보호자가 아이를 등록하고 코드를 받는다.
        String createResponse = mockMvc.perform(post("/api/guardians/me/children")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "김아이", "regionName": "대구광역시 북구"}
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String linkCode = JsonPath.read(createResponse, "$.linkCode");

        // 2. 아이 기기에서 코드로 로그인한다. 토큰 없이 부를 수 있다.
        String loginResponse = mockMvc.perform(post("/api/auth/child/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"linkCode\": \"" + linkCode + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isString())
                .andExpect(jsonPath("$.expiresIn").value(30 * 24 * 60 * 60))
                .andReturn().getResponse().getContentAsString();
        String childToken = JsonPath.read(loginResponse, "$.accessToken");

        // 3. 아이 토큰으로 보호자 API를 부르면 403이다.
        mockMvc.perform(get("/api/guardians/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // 4. 같은 코드로 다시 로그인하면 401이다.
        mockMvc.perform(post("/api/auth/child/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"linkCode\": \"" + linkCode + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_LINK_CODE"));
    }

    @Test
    void 코드가_숫자_6자리가_아니면_400과_INVALID_INPUT을_돌려준다() throws Exception {
        mockMvc.perform(post("/api/auth/child/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"linkCode": "12ab"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value("linkCode"));
    }
}
