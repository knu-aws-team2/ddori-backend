package com.knuawsteam2.backend.training;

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
import java.util.List;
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
class ChildBadgeControllerTest {

    static final String BADGES_URL = "/api/children/me/badges";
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
    String childToken;

    @BeforeEach
    void setUp() {
        guardian = guardianRepository.save(new Guardian("badgeparent01", "encoded-password", "김보호"));
        child = childRepository.save(new Child(guardian, "김아이", "대구광역시 북구"));
        childToken = jwtIssuer.issueAccessToken(child.getId(), Role.CHILD);
    }

    @Test
    void 훈련_전에는_배지_5종이_모두_미획득_상태와_진행도_0으로_조회된다() throws Exception {
        mockMvc.perform(get(BADGES_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[0].code").value("FIRST_TRAINING"))
                .andExpect(jsonPath("$[0].name").value("준비 새싹"))
                .andExpect(jsonPath("$[0].sectionId").doesNotExist())
                .andExpect(jsonPath("$[0].sectionCode").doesNotExist())
                .andExpect(jsonPath("$[0].requiredLessonCount").value(1))
                .andExpect(jsonPath("$[0].currentLessonCount").value(0))
                .andExpect(jsonPath("$[0].earned").value(false))
                .andExpect(jsonPath("$[0].earnedAt").doesNotExist())
                .andExpect(jsonPath("$[1].code").value("EARTHQUAKE_MASTER"))
                .andExpect(jsonPath("$[1].name").value("튼튼 거북이"))
                .andExpect(jsonPath("$[1].sectionCode").value("EARTHQUAKE"))
                .andExpect(jsonPath("$[1].requiredLessonCount").value(3))
                .andExpect(jsonPath("$[1].currentLessonCount").value(0))
                .andExpect(jsonPath("$[1].earned").value(false))
                .andExpect(jsonPath("$[2].code").value("WATER_MASTER"))
                .andExpect(jsonPath("$[2].sectionCode").value("WATER"))
                .andExpect(jsonPath("$[3].code").value("FIRE_MASTER"))
                .andExpect(jsonPath("$[3].sectionCode").value("FIRE"))
                .andExpect(jsonPath("$[4].code").value("HEAT_MASTER"))
                .andExpect(jsonPath("$[4].sectionCode").value("HEAT"));
    }

    @Test
    void 레슨을_완료하면_획득한_배지와_진행도가_반영되고_진행도는_목표치를_넘지_않는다() throws Exception {
        TrainingSection earthquake = sectionRepository.findByCode("EARTHQUAKE").orElseThrow();
        TrainingLesson lesson3 = lessonRepository.saveAndFlush(new TrainingLesson(earthquake, 3, "학교에서 흔들릴 때", "학교 지진 대피"));
        TrainingLesson lesson4 = lessonRepository.saveAndFlush(new TrainingLesson(earthquake, 4, "대피한 뒤", "지진 대피 후 행동"));
        List<TrainingLesson> lessons = lessonRepository.findAllBySectionIdOrderByStepAsc(earthquake.getId());

        // 1단계 완료 -> 준비 새싹 획득, 지진 배지는 1 / 3 진행
        completeLesson(lessons.get(0).getId());

        mockMvc.perform(get(BADGES_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("FIRST_TRAINING"))
                .andExpect(jsonPath("$[0].earned").value(true))
                .andExpect(jsonPath("$[0].earnedAt").isNotEmpty())
                .andExpect(jsonPath("$[0].currentLessonCount").value(1))
                .andExpect(jsonPath("$[1].code").value("EARTHQUAKE_MASTER"))
                .andExpect(jsonPath("$[1].earned").value(false))
                .andExpect(jsonPath("$[1].earnedAt").doesNotExist())
                .andExpect(jsonPath("$[1].currentLessonCount").value(1))
                .andExpect(jsonPath("$[2].currentLessonCount").value(0));

        // 2, 3, 4단계까지 완료 -> 지진 배지도 획득, currentLessonCount는 4가 아니라 상한(1, 3) 유지
        completeLesson(lessons.get(1).getId());
        completeLesson(lesson3.getId());
        completeLesson(lesson4.getId());

        mockMvc.perform(get(BADGES_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].earned").value(true))
                .andExpect(jsonPath("$[0].currentLessonCount").value(1))
                .andExpect(jsonPath("$[1].earned").value(true))
                .andExpect(jsonPath("$[1].earnedAt").isNotEmpty())
                .andExpect(jsonPath("$[1].currentLessonCount").value(3))
                .andExpect(jsonPath("$[2].earned").value(false))
                .andExpect(jsonPath("$[2].currentLessonCount").value(0));
    }

    @Test
    void 다른_아이의_배지와_완료_기록은_내_배지_목록에_영향을_주지_않는다() throws Exception {
        Child other = childRepository.save(new Child(guardian, "이아이", "대구광역시 북구"));
        String otherToken = jwtIssuer.issueAccessToken(other.getId(), Role.CHILD);
        TrainingSection earthquake = sectionRepository.findByCode("EARTHQUAKE").orElseThrow();
        TrainingLesson lesson1 = lessonRepository.findAllBySectionIdOrderByStepAsc(earthquake.getId()).getFirst();

        mockMvc.perform(post(COMPLETION_URL_TEMPLATE, lesson1.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wrongQuestionIds": []}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get(BADGES_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].earned").value(false))
                .andExpect(jsonPath("$[0].currentLessonCount").value(0))
                .andExpect(jsonPath("$[1].currentLessonCount").value(0));
    }

    @Test
    void 인증과_역할_권한을_검사한다() throws Exception {
        String guardianToken = jwtIssuer.issueAccessToken(guardian.getId(), Role.GUARDIAN);
        String adminToken = jwtIssuer.issueAccessToken(1L, Role.ADMIN);
        String missingChildToken = jwtIssuer.issueAccessToken(999_999L, Role.CHILD);

        mockMvc.perform(get(BADGES_URL))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(get(BADGES_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + missingChildToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(get(BADGES_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(get(BADGES_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    private void completeLesson(Long lessonId) throws Exception {
        mockMvc.perform(post(COMPLETION_URL_TEMPLATE, lessonId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wrongQuestionIds": []}
                                """))
                .andExpect(status().isOk());
    }
}
