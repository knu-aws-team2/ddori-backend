package com.knuawsteam2.backend.shelter;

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
import org.junit.jupiter.api.BeforeEach;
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
class ChildShelterControllerTest {

    static final String SHELTERS_URL = "/api/children/me/shelters";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtIssuer jwtIssuer;

    @Autowired
    GuardianRepository guardianRepository;

    @Autowired
    ChildRepository childRepository;

    Guardian guardian;

    @BeforeEach
    void setUp() {
        guardian = guardianRepository.save(new Guardian("shelterparent01", "encoded-password", "김보호"));
    }

    @Test
    void 북구_아이는_북구_옥외대피소_63곳을_이름_순서로_받는다() throws Exception {
        String token = childToken("대구광역시 북구");

        // 초기 데이터에서 이름 순서상 첫 번째는 "강북고등학교", 마지막은 "함지초등학교"다. (가나다 순)
        mockMvc.perform(get(SHELTERS_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(63))
                .andExpect(jsonPath("$[0].id").isNumber())
                .andExpect(jsonPath("$[0].name").value("강북고등학교"))
                .andExpect(jsonPath("$[0].address").isString())
                .andExpect(jsonPath("$[0].latitude").isNumber())
                .andExpect(jsonPath("$[0].longitude").isNumber())
                .andExpect(jsonPath("$[0].type").value("운동장"))
                .andExpect(jsonPath("$[0].regionName").doesNotExist())
                .andExpect(jsonPath("$[62].name").value("함지초등학교"));
    }

    @Test
    void 실내구호소인_학교_유형은_넣지_않고_이름_공백은_정리돼_있다() throws Exception {
        String token = childToken("대구광역시 북구");

        mockMvc.perform(get(SHELTERS_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.type == '학교')]").isEmpty())
                .andExpect(jsonPath("$[?(@.name == '한강근린 공원')]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.name == '신암초등학교')]").isNotEmpty());
    }

    @Test
    void 데이터가_없는_지역이나_지역이_없는_아이는_빈_배열을_받는다() throws Exception {
        mockMvc.perform(get(SHELTERS_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken("대구광역시 중구")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get(SHELTERS_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken(null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void 인증과_역할_권한을_검사한다() throws Exception {
        String guardianToken = jwtIssuer.issueAccessToken(guardian.getId(), Role.GUARDIAN);
        String adminToken = jwtIssuer.issueAccessToken(1L, Role.ADMIN);
        String missingChildToken = jwtIssuer.issueAccessToken(999_999L, Role.CHILD);

        mockMvc.perform(get(SHELTERS_URL))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(get(SHELTERS_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + missingChildToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(get(SHELTERS_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(get(SHELTERS_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    private String childToken(String regionName) {
        Child child = childRepository.save(new Child(guardian, "김아이", regionName));
        return jwtIssuer.issueAccessToken(child.getId(), Role.CHILD);
    }
}
