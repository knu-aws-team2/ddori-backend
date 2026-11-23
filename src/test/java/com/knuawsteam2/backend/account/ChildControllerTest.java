package com.knuawsteam2.backend.account;

import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.global.security.JwtIssuer;
import com.knuawsteam2.backend.global.security.Role;
import org.junit.jupiter.api.BeforeEach;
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
class ChildControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtIssuer jwtIssuer;

    @Autowired
    GuardianRepository guardianRepository;

    String guardianToken;

    @BeforeEach
    void setUp() {
        Guardian guardian = guardianRepository.save(new Guardian("parent01", "encoded-password", "김보호"));
        guardianToken = jwtIssuer.issueAccessToken(guardian.getId(), Role.GUARDIAN);
    }

    @Test
    void 보호자가_아이를_등록하면_201과_6자리_연결_코드를_돌려준다() throws Exception {
        mockMvc.perform(post("/api/guardians/me/children")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "김아이", "regionName": "대구광역시 북구"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("김아이"))
                .andExpect(jsonPath("$.linkCode").value(matchesPattern("^\\d{6}$")))
                .andExpect(jsonPath("$.linkCodeExpiresAt").isString());
    }

    @Test
    void 등록한_아이가_목록에_나오고_목록에는_연결_코드가_없다() throws Exception {
        mockMvc.perform(post("/api/guardians/me/children")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "김아이", "regionName": "대구광역시 북구"}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/guardians/me/children")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("김아이"))
                .andExpect(jsonPath("$[0].linkCode").doesNotExist());
    }

    @Test
    void 코드를_재발급하면_이전_코드로는_로그인할_수_없고_새_코드로는_된다() throws Exception {
        String createResponse = mockMvc.perform(post("/api/guardians/me/children")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "김아이", "regionName": "대구광역시 북구"}
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Integer childId = JsonPath.read(createResponse, "$.id");
        String oldCode = JsonPath.read(createResponse, "$.linkCode");

        String reissueResponse = mockMvc.perform(post("/api/guardians/me/children/" + childId + "/link-code")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.linkCode").value(matchesPattern("^\\d{6}$")))
                .andExpect(jsonPath("$.linkCodeExpiresAt").isString())
                .andReturn().getResponse().getContentAsString();
        String newCode = JsonPath.read(reissueResponse, "$.linkCode");

        mockMvc.perform(post("/api/auth/child/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"linkCode\": \"" + oldCode + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_LINK_CODE"));

        mockMvc.perform(post("/api/auth/child/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"linkCode\": \"" + newCode + "\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void 다른_보호자의_아이_코드를_재발급하면_404와_CHILD_NOT_FOUND를_돌려준다() throws Exception {
        Guardian other = guardianRepository.save(new Guardian("parent02", "encoded-password", "이보호"));
        String otherToken = jwtIssuer.issueAccessToken(other.getId(), Role.GUARDIAN);
        String createResponse = mockMvc.perform(post("/api/guardians/me/children")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "이아이", "regionName": "대구광역시 북구"}
                                """))
                .andReturn().getResponse().getContentAsString();
        Integer othersChildId = JsonPath.read(createResponse, "$.id");

        mockMvc.perform(post("/api/guardians/me/children/" + othersChildId + "/link-code")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CHILD_NOT_FOUND"));
    }

    @Test
    void 이름이_비어_있으면_400과_INVALID_INPUT을_돌려준다() throws Exception {
        mockMvc.perform(post("/api/guardians/me/children")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": " ", "regionName": "대구광역시 북구"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value("name"));
    }

    @Test
    void 아이_토큰으로_부르면_403과_FORBIDDEN을_돌려준다() throws Exception {
        String childToken = jwtIssuer.issueAccessToken(1L, Role.CHILD);

        mockMvc.perform(post("/api/guardians/me/children")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "김아이", "regionName": "대구광역시 북구"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void 토큰_없이_부르면_403이_아니라_401을_돌려준다() throws Exception {
        mockMvc.perform(get("/api/guardians/me/children"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void 등록하면_응답과_목록에_지역이_나온다() throws Exception {
        mockMvc.perform(post("/api/guardians/me/children")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "김아이", "regionName": "대구광역시 북구"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.regionName").value("대구광역시 북구"));

        mockMvc.perform(get("/api/guardians/me/children")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].regionName").value("대구광역시 북구"));
    }

    @Test
    void 지역이_없으면_400과_INVALID_INPUT() throws Exception {
        mockMvc.perform(post("/api/guardians/me/children")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "김아이"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors.length()").value(1))
                .andExpect(jsonPath("$.errors[0].field").value("regionName"));
    }

    @Test
    void 빈_문자열_지역도_오류_하나만_돌려준다() throws Exception {
        mockMvc.perform(post("/api/guardians/me/children")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "김아이", "regionName": ""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.length()").value(1))
                .andExpect(jsonPath("$.errors[0].field").value("regionName"));
    }

    @Test
    void 목록에_없는_지역이면_400() throws Exception {
        mockMvc.perform(post("/api/guardians/me/children")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "김아이", "regionName": "대구 북구"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("regionName"))
                .andExpect(jsonPath("$.errors[0].message").value("지역을 목록에서 골라 주세요."));
    }

    @Test
    void 지역_앞뒤_공백은_다듬어_저장한다() throws Exception {
        mockMvc.perform(post("/api/guardians/me/children")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "김아이", "regionName": " 대구광역시 북구 "}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.regionName").value("대구광역시 북구"));
    }
}
