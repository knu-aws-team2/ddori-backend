package com.knuawsteam2.backend.shelter;

import static org.assertj.core.api.Assertions.assertThat;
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
class GuardianChildShelterControllerTest {

    static final String GUARDIAN_SHELTERS_URL = "/api/guardians/me/children/{childId}/shelters";
    static final String CHILD_SHELTERS_URL = "/api/children/me/shelters";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtIssuer jwtIssuer;

    @Autowired
    GuardianRepository guardianRepository;

    @Autowired
    ChildRepository childRepository;

    Guardian guardian;
    Child child;
    String guardianToken;

    @BeforeEach
    void setUp() {
        guardian = guardianRepository.save(new Guardian("shelterparent11", "encoded-password", "김보호"));
        child = childRepository.save(new Child(guardian, "김아이", "대구광역시 북구"));
        guardianToken = jwtIssuer.issueAccessToken(guardian.getId(), Role.GUARDIAN);
    }

    @Test
    void 내_아이_동네_대피소가_아이용_API와_같은_값으로_온다() throws Exception {
        String childToken = jwtIssuer.issueAccessToken(child.getId(), Role.CHILD);

        String guardianBody = mockMvc.perform(get(GUARDIAN_SHELTERS_URL, child.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(63))
                .andExpect(jsonPath("$[0].name").value("강북고등학교"))
                .andReturn().getResponse().getContentAsString();

        String childBody = mockMvc.perform(get(CHILD_SHELTERS_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(guardianBody).isEqualTo(childBody);
    }

    @Test
    void 같은_보호자라도_아이마다_자기_지역_대피소를_받는다() throws Exception {
        Child sibling = childRepository.save(new Child(guardian, "김동생", "대구광역시 중구"));

        mockMvc.perform(get(GUARDIAN_SHELTERS_URL, child.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(63));

        // 중구는 아직 대피소 데이터가 없다.
        mockMvc.perform(get(GUARDIAN_SHELTERS_URL, sibling.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void 지역이_없는_아이는_빈_배열을_받는다() throws Exception {
        Child noRegion = childRepository.save(new Child(guardian, "김옛날", null));

        mockMvc.perform(get(GUARDIAN_SHELTERS_URL, noRegion.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void 남의_아이와_없는_아이는_404_CHILD_NOT_FOUND() throws Exception {
        Guardian other = guardianRepository.save(new Guardian("shelterparent12", "encoded-password", "이보호"));
        Child othersChild = childRepository.save(new Child(other, "이아이", "대구광역시 북구"));

        mockMvc.perform(get(GUARDIAN_SHELTERS_URL, othersChild.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CHILD_NOT_FOUND"));

        mockMvc.perform(get(GUARDIAN_SHELTERS_URL, 999_999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CHILD_NOT_FOUND"));
    }

    @Test
    void 아이와_관리자_토큰은_403_토큰이_없거나_보호자가_없으면_401() throws Exception {
        String childToken = jwtIssuer.issueAccessToken(child.getId(), Role.CHILD);
        String adminToken = jwtIssuer.issueAccessToken(1L, Role.ADMIN);
        String missingGuardianToken = jwtIssuer.issueAccessToken(999_999L, Role.GUARDIAN);

        mockMvc.perform(get(GUARDIAN_SHELTERS_URL, child.getId()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(get(GUARDIAN_SHELTERS_URL, child.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + missingGuardianToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(get(GUARDIAN_SHELTERS_URL, child.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(get(GUARDIAN_SHELTERS_URL, child.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }
}
