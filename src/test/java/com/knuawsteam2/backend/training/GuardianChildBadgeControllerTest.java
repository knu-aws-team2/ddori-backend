package com.knuawsteam2.backend.training;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class GuardianChildBadgeControllerTest {

    static final String GUARDIAN_BADGES_URL = "/api/guardians/me/children/{childId}/badges";
    static final String CHILD_BADGES_URL = "/api/children/me/badges";
    static final String COMPLETION_URL_TEMPLATE = "/api/children/me/training/lessons/{lessonId}/completion";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtIssuer jwtIssuer;

    @Autowired
    GuardianRepository guardianRepository;

    @Autowired
    ChildRepository childRepository;

    @Autowired
    TrainingSectionRepository sectionRepository;

    @Autowired
    TrainingLessonRepository lessonRepository;

    Guardian guardian;
    Child child;
    String guardianToken;
    String childToken;

    @BeforeEach
    void setUp() {
        guardian = guardianRepository.save(new Guardian("badgeparent01", "encoded-password", "김보호"));
        child = childRepository.save(new Child(guardian, "김아이", "대구광역시 북구"));
        guardianToken = jwtIssuer.issueAccessToken(guardian.getId(), Role.GUARDIAN);
        childToken = jwtIssuer.issueAccessToken(child.getId(), Role.CHILD);
    }

    @Test
    void 내_아이의_배지_5종이_아이용_API와_같은_값으로_온다() throws Exception {
        // 레슨 하나를 완료해 획득한 배지와 진행 중인 배지가 섞인 상태를 만든다.
        TrainingSection earthquake = sectionRepository.findByCode("EARTHQUAKE").orElseThrow();
        TrainingLesson lesson1 = lessonRepository.findAllBySectionIdOrderByStepAsc(earthquake.getId()).getFirst();
        mockMvc.perform(post(COMPLETION_URL_TEMPLATE, lesson1.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wrongQuestionIds": []}
                                """))
                .andExpect(status().isOk());

        String guardianBody = mockMvc.perform(get(GUARDIAN_BADGES_URL, child.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[0].code").value("FIRST_TRAINING"))
                .andExpect(jsonPath("$[0].earned").value(true))
                .andExpect(jsonPath("$[1].code").value("EARTHQUAKE_MASTER"))
                .andExpect(jsonPath("$[1].earned").value(false))
                .andExpect(jsonPath("$[1].currentLessonCount").value(1))
                .andReturn().getResponse().getContentAsString();

        String childBody = mockMvc.perform(get(CHILD_BADGES_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(guardianBody).isEqualTo(childBody);
    }

    @Test
    void 남의_아이와_없는_아이는_404_CHILD_NOT_FOUND() throws Exception {
        Guardian other = guardianRepository.save(new Guardian("badgeparent02", "encoded-password", "이보호"));
        Child othersChild = childRepository.save(new Child(other, "이아이", "대구광역시 북구"));

        mockMvc.perform(get(GUARDIAN_BADGES_URL, othersChild.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CHILD_NOT_FOUND"));

        mockMvc.perform(get(GUARDIAN_BADGES_URL, 999_999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CHILD_NOT_FOUND"));
    }

    @Test
    void 같은_보호자의_다른_아이_배지는_서로_섞이지_않는다() throws Exception {
        Child sibling = childRepository.save(new Child(guardian, "김동생", "대구광역시 북구"));
        TrainingSection earthquake = sectionRepository.findByCode("EARTHQUAKE").orElseThrow();
        TrainingLesson lesson1 = lessonRepository.findAllBySectionIdOrderByStepAsc(earthquake.getId()).getFirst();

        mockMvc.perform(post(COMPLETION_URL_TEMPLATE, lesson1.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wrongQuestionIds": []}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get(GUARDIAN_BADGES_URL, sibling.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("FIRST_TRAINING"))
                .andExpect(jsonPath("$[0].earned").value(false))
                .andExpect(jsonPath("$[0].currentLessonCount").value(0))
                .andExpect(jsonPath("$[1].code").value("EARTHQUAKE_MASTER"))
                .andExpect(jsonPath("$[1].currentLessonCount").value(0));
    }

    @Test
    void 아이와_관리자_토큰은_403_토큰이_없거나_보호자가_없으면_401() throws Exception {
        String adminToken = jwtIssuer.issueAccessToken(1L, Role.ADMIN);
        String missingGuardianToken = jwtIssuer.issueAccessToken(999_999L, Role.GUARDIAN);

        mockMvc.perform(get(GUARDIAN_BADGES_URL, child.getId()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(get(GUARDIAN_BADGES_URL, child.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + missingGuardianToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(get(GUARDIAN_BADGES_URL, child.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(get(GUARDIAN_BADGES_URL, child.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }
}
