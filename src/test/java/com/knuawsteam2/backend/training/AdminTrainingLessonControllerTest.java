package com.knuawsteam2.backend.training;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.global.security.JwtIssuer;
import com.knuawsteam2.backend.global.security.Role;
import java.util.List;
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
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class AdminTrainingLessonControllerTest {

    static final String URL = "/api/admin/training/lessons";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtIssuer jwtIssuer;

    @Autowired
    TrainingSectionRepository sectionRepository;

    final JsonMapper jsonMapper = JsonMapper.builder().build();

    String adminToken() throws Exception {
        String response = mockMvc.perform(post("/api/auth/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loginId\":\"testadmin\",\"password\":\"test-admin-pass1\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.accessToken");
    }

    Long earthquakeId() {
        return sectionRepository.findByCode("EARTHQUAKE").orElseThrow().getId();
    }

    ResultActions call(Object body) throws Exception {
        return mockMvc.perform(post(URL)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(body)));
    }

    @Test
    void 관리자는_레슨을_저장하고_201을_받는다() throws Exception {
        call(AdminLessonFixtures.request(earthquakeId(), AdminLessonFixtures.fourQuestions()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.sectionId").value(earthquakeId()))
                .andExpect(jsonPath("$.step").isNumber())
                .andExpect(jsonPath("$.title").value("엘리베이터에 있을 때"))
                .andExpect(jsonPath("$.questionCount").value(4));
    }

    @Test
    void 토큰이_없으면_401_보호자_토큰이면_403() throws Exception {
        String body = jsonMapper.writeValueAsString(AdminLessonFixtures.request(earthquakeId(), AdminLessonFixtures.fourQuestions()));
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post(URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtIssuer.issueAccessToken(1L, Role.GUARDIAN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void 문제가_4개가_아니거나_제목이_비면_400_INVALID_INPUT() throws Exception {
        List<AdminQuestionRequest> three = AdminLessonFixtures.fourQuestions().subList(0, 3);
        call(AdminLessonFixtures.request(earthquakeId(), three))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        call(new AdminLessonCreateRequest(earthquakeId(), " ", "주제", AdminLessonFixtures.fourQuestions()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    void 없는_섹션이면_404_SECTION_NOT_FOUND() throws Exception {
        call(AdminLessonFixtures.request(999_999L, AdminLessonFixtures.fourQuestions()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SECTION_NOT_FOUND"));
    }

    @Test
    void 검증에_실패하면_422_INVALID_QUESTION과_실패한_문제_위치를_돌려준다() throws Exception {
        AdminQuestionRequest notInGuide = new AdminQuestionRequest(
                QuestionType.OX, "엘리베이터를 타고 내려가요", List.of("O", "X"), List.of("X"), "계단으로 가요",
                "earthquake.md", "엘리베이터를 타고 빨리 내려갑니다");
        List<AdminQuestionRequest> questions = List.of(
                AdminLessonFixtures.ox("흔들릴 때 탁자 아래로 들어가요"), notInGuide,
                AdminLessonFixtures.multipleChoice(), AdminLessonFixtures.ordering());

        call(AdminLessonFixtures.request(earthquakeId(), questions))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INVALID_QUESTION"))
                .andExpect(jsonPath("$.rejections.length()").value(1))
                .andExpect(jsonPath("$.rejections[0].index").value(1))
                .andExpect(jsonPath("$.rejections[0].type").value("OX"))
                .andExpect(jsonPath("$.rejections[0].reason").value("SOURCE_QUOTE_NOT_FOUND"));
    }

    @Test
    void 관리자는_섹션과_레슨_목록을_받는다() throws Exception {
        mockMvc.perform(get("/api/admin/training/sections").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].code").value("EARTHQUAKE"))
                .andExpect(jsonPath("$[0].lessons[0].step").value(1))
                .andExpect(jsonPath("$[0].lessons[0].topic").isNotEmpty());
    }

    @Test
    void 목록도_토큰이_없으면_401_아이_토큰이면_403() throws Exception {
        mockMvc.perform(get("/api/admin/training/sections"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/training/sections")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtIssuer.issueAccessToken(1L, Role.CHILD)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void 제목에_중간점이나_줄표가_있으면_400_INVALID_INPUT() throws Exception {
        for (String title : new String[] {"지진\u00B7화재", "지진\u2014화재"}) {
            call(new AdminLessonCreateRequest(earthquakeId(), title, "주제", AdminLessonFixtures.fourQuestions()))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                    .andExpect(jsonPath("$.errors[0].field").value("title"));
        }
    }

    @Test
    void 관리자는_섹션별_추천_주제를_받고_저장하면_used가_true가_된다() throws Exception {
        String token = adminToken();
        String url = "/api/admin/training/sections/" + earthquakeId() + "/topic-suggestions";

        mockMvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].topic").value("지진으로 흔들릴 때는?"))
                .andExpect(jsonPath("$[0].sourceId").value("earthquake.md"))
                .andExpect(jsonPath("$[0].used").value(false));

        call(new AdminLessonCreateRequest(
                earthquakeId(), "지진으로 흔들릴 때", "지진으로 흔들릴 때는?", AdminLessonFixtures.fourQuestions()))
                .andExpect(status().isCreated());

        mockMvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].used").value(true));
    }

    @Test
    void 추천_주제_조회_없는_섹션이면_404_권한이_없으면_401과_403() throws Exception {
        mockMvc.perform(get("/api/admin/training/sections/999999/topic-suggestions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SECTION_NOT_FOUND"));

        String url = "/api/admin/training/sections/" + earthquakeId() + "/topic-suggestions";
        mockMvc.perform(get(url))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get(url)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtIssuer.issueAccessToken(1L, Role.GUARDIAN)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }
}
