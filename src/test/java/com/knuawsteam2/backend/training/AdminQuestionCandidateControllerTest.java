package com.knuawsteam2.backend.training;

import static org.assertj.core.api.Assertions.assertThat;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class AdminQuestionCandidateControllerTest {

    static final String URL = "/api/admin/training/question-candidates";
    static final String BODY_ONE_EACH =
            "{\"topic\":\"엘리베이터에 있을 때\",\"oxCount\":1,\"multipleChoiceCount\":1,\"orderingCount\":1}";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtIssuer jwtIssuer;

    @Autowired
    TrainingQuestionRepository questionRepository;

    String adminToken() throws Exception {
        String response = mockMvc.perform(post("/api/auth/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loginId\":\"testadmin\",\"password\":\"test-admin-pass1\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.accessToken");
    }

    ResultActions call(String body) throws Exception {
        return mockMvc.perform(post(URL)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    @Test
    void 관리자는_후보를_받는다() throws Exception {
        call(BODY_ONE_EACH)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requestedCount").value(3))
                .andExpect(jsonPath("$.candidates.length()").value(3))
                .andExpect(jsonPath("$.candidates[0].sourceId").isNotEmpty())
                .andExpect(jsonPath("$.candidates[0].sourceUri").value(org.hamcrest.Matchers.startsWith("fake://")))
                .andExpect(jsonPath("$.candidates[0].sourceQuote").isNotEmpty())
                .andExpect(jsonPath("$.candidates[0].relevanceScore").isNumber());
    }

    @Test
    void 후보를_만들어도_문제_테이블은_그대로다() throws Exception {
        long before = questionRepository.count();

        call(BODY_ONE_EACH).andExpect(status().isOk());

        assertThat(questionRepository.count()).isEqualTo(before);
    }

    @Test
    void 토큰이_없으면_401_보호자_토큰이면_403() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(BODY_ONE_EACH))
                .andExpect(status().isUnauthorized());

        String guardianToken = jwtIssuer.issueAccessToken(1L, Role.GUARDIAN);
        mockMvc.perform(post(URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY_ONE_EACH))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void 수가_범위를_벗어나면_400_INVALID_INPUT() throws Exception {
        for (String body : new String[] {
            "{\"topic\":\"지진\",\"oxCount\":0,\"multipleChoiceCount\":0,\"orderingCount\":0}",
            "{\"topic\":\"지진\",\"oxCount\":5,\"multipleChoiceCount\":0,\"orderingCount\":0}",
            "{\"topic\":\"지진\",\"oxCount\":3,\"multipleChoiceCount\":3,\"orderingCount\":1}",
            "{\"topic\":\"지진\",\"oxCount\":-1,\"multipleChoiceCount\":2,\"orderingCount\":0}"}) {
            call(body)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        }
    }

    @Test
    void 주제가_없거나_비면_400_INVALID_INPUT() throws Exception {
        for (String body : new String[] {
            "{\"oxCount\":1,\"multipleChoiceCount\":0,\"orderingCount\":0}",
            "{\"topic\":\"  \",\"oxCount\":1,\"multipleChoiceCount\":0,\"orderingCount\":0}"}) {
            call(body)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        }
    }
}
