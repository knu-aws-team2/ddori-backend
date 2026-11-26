package com.knuawsteam2.backend.qa;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.account.Guardian;
import com.knuawsteam2.backend.account.GuardianRepository;
import com.knuawsteam2.backend.global.retrieval.KnowledgeBaseRetriever;
import com.knuawsteam2.backend.global.security.JwtIssuer;
import com.knuawsteam2.backend.global.security.Role;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class ChildQaControllerTest {

    static final String URL = "/api/children/me/qa";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtIssuer jwtIssuer;

    @Autowired
    GuardianRepository guardianRepository;

    @Autowired
    ChildRepository childRepository;

    @MockitoBean
    KnowledgeBaseRetriever retriever;

    Guardian guardian;
    String childToken;

    @BeforeEach
    void setUp() {
        guardian = guardianRepository.save(new Guardian("qaparent01", "encoded-password", "김보호"));
        Child child = childRepository.save(new Child(guardian, "김아이", "대구광역시 북구"));
        childToken = jwtIssuer.issueAccessToken(child.getId(), Role.CHILD);
        when(retriever.retrieve(org.mockito.ArgumentMatchers.any()))
                .thenReturn(new com.knuawsteam2.backend.global.retrieval.FakeKnowledgeBaseRetriever().retrieve("q"));
    }

    private org.springframework.test.web.servlet.ResultActions ask(String token, String body) throws Exception {
        var request = post(URL).contentType(MediaType.APPLICATION_JSON).content(body);
        if (token != null) {
            request = request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        return mockMvc.perform(request);
    }

    @Test
    void 아이가_물으면_근거와_출처_인용이_담긴_답을_받는다() throws Exception {
        ask(childToken, "{\"question\":\"지진이 나면 어떻게 해요?\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.grounded").value(true))
                .andExpect(jsonPath("$.answer").isString())
                .andExpect(jsonPath("$.sources[0].fileName").value("earthquake.md"))
                .andExpect(jsonPath("$.sources[0].title").value("지진 국민행동요령"))
                .andExpect(jsonPath("$.sources[0].quotes").isNotEmpty());
    }

    @Test
    void 근거_조각이_없으면_grounded_false와_빈_출처를_받는다() throws Exception {
        when(retriever.retrieve(org.mockito.ArgumentMatchers.any())).thenReturn(List.of());

        ask(childToken, "{\"question\":\"오늘 날씨 어때?\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.grounded").value(false))
                .andExpect(jsonPath("$.answer").value(QaResponse.NOT_GROUNDED_ANSWER))
                .andExpect(jsonPath("$.sources.length()").value(0));
    }

    @Test
    void 빈_질문과_201자_질문은_INVALID_INPUT이다() throws Exception {
        ask(childToken, "{\"question\":\"   \"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        ask(childToken, "{\"question\":\"" + "가".repeat(201) + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    void 깨진_JSON은_INVALID_REQUEST_BODY다() throws Exception {
        ask(childToken, "{\"question\":")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST_BODY"));
    }

    @Test
    void 인증과_역할_권한을_검사한다() throws Exception {
        String body = "{\"question\":\"지진이 나면 어떻게 해요?\"}";
        String guardianToken = jwtIssuer.issueAccessToken(guardian.getId(), Role.GUARDIAN);
        String missingChildToken = jwtIssuer.issueAccessToken(999_999L, Role.CHILD);

        ask(null, body).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        ask(guardianToken, body).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        ask(missingChildToken, body)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }
}
