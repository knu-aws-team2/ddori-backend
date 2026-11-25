package com.knuawsteam2.backend.training;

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
import java.time.Instant;
import java.util.List;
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
class ChildTrainingControllerTest {

    static final String SECTIONS_URL = "/api/children/me/training/sections";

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

    @Autowired
    TrainingLessonCompletionRepository completionRepository;

    Guardian guardian;
    Child child;
    String childToken;

    @BeforeEach
    void setUp() {
        guardian = guardianRepository.save(new Guardian("training01", "encoded-password", "김보호"));
        child = childRepository.save(new Child(guardian, "김아이", "대구광역시 북구"));
        childToken = jwtIssuer.issueAccessToken(child.getId(), Role.CHILD);
    }

    @Test
    void 아이_토큰으로_학습_경로를_조회하면_섹션_4개와_초기_상태가_나온다() throws Exception {
        mockMvc.perform(get(SECTIONS_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].code").value("EARTHQUAKE"))
                .andExpect(jsonPath("$[0].disasterGroup").value("지진"))
                .andExpect(jsonPath("$[0].displayOrder").value(1))
                .andExpect(jsonPath("$[0].completedLessonCount").value(0))
                .andExpect(jsonPath("$[0].totalLessonCount").value(2))
                .andExpect(jsonPath("$[0].lessons[0].step").value(1))
                .andExpect(jsonPath("$[0].lessons[0].status").value("AVAILABLE"))
                .andExpect(jsonPath("$[0].lessons[0].topic").doesNotExist())
                .andExpect(jsonPath("$[0].lessons[1].step").value(2))
                .andExpect(jsonPath("$[0].lessons[1].status").value("LOCKED"))
                .andExpect(jsonPath("$[1].code").value("WATER"))
                .andExpect(jsonPath("$[1].disasterGroup").value("비와 물"))
                .andExpect(jsonPath("$[1].lessons[0].status").value("AVAILABLE"))
                .andExpect(jsonPath("$[2].code").value("FIRE"))
                .andExpect(jsonPath("$[3].code").value("HEAT"));
    }

    @Test
    void 완료한_레슨이_있으면_COMPLETED와_다음_AVAILABLE과_진행률이_반영된다() throws Exception {
        TrainingSection earthquake = sectionRepository.findByCode("EARTHQUAKE").orElseThrow();
        List<TrainingLesson> lessons = lessonRepository.findAllBySectionIdOrderByStepAsc(earthquake.getId());
        completionRepository.save(new TrainingLessonCompletion(child, lessons.getFirst(), Instant.now()));

        mockMvc.perform(get(SECTIONS_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("EARTHQUAKE"))
                .andExpect(jsonPath("$[0].completedLessonCount").value(1))
                .andExpect(jsonPath("$[0].totalLessonCount").value(2))
                .andExpect(jsonPath("$[0].lessons[0].status").value("COMPLETED"))
                .andExpect(jsonPath("$[0].lessons[1].status").value("AVAILABLE"));
    }

    @Test
    void 다른_아이의_완료_기록은_내_학습_경로에_영향을_주지_않는다() throws Exception {
        Child other = childRepository.save(new Child(guardian, "이아이", "대구광역시 북구"));
        TrainingSection earthquake = sectionRepository.findByCode("EARTHQUAKE").orElseThrow();
        List<TrainingLesson> lessons = lessonRepository.findAllBySectionIdOrderByStepAsc(earthquake.getId());
        completionRepository.save(new TrainingLessonCompletion(other, lessons.getFirst(), Instant.now()));

        mockMvc.perform(get(SECTIONS_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].completedLessonCount").value(0))
                .andExpect(jsonPath("$[0].lessons[0].status").value("AVAILABLE"))
                .andExpect(jsonPath("$[0].lessons[1].status").value("LOCKED"));
    }

    @Test
    void 보호자_토큰은_403_FORBIDDEN() throws Exception {
        String guardianToken = jwtIssuer.issueAccessToken(guardian.getId(), Role.GUARDIAN);

        mockMvc.perform(get(SECTIONS_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void 토큰이_없으면_401() throws Exception {
        mockMvc.perform(get(SECTIONS_URL))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void 토큰의_아이가_없으면_401_UNAUTHORIZED() throws Exception {
        String missingChildToken = jwtIssuer.issueAccessToken(999_999L, Role.CHILD);

        mockMvc.perform(get(SECTIONS_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + missingChildToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }
}
