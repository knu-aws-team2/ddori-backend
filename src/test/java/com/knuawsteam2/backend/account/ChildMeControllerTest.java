package com.knuawsteam2.backend.account;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.global.security.JwtIssuer;
import com.knuawsteam2.backend.global.security.Role;
import com.knuawsteam2.backend.training.TrainingLesson;
import com.knuawsteam2.backend.training.TrainingLessonCompletion;
import com.knuawsteam2.backend.training.TrainingLessonCompletionRepository;
import com.knuawsteam2.backend.training.TrainingLessonRepository;
import java.time.Instant;
import java.util.List;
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
class ChildMeControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtIssuer jwtIssuer;

    @Autowired
    GuardianRepository guardianRepository;

    @Autowired
    ChildRepository childRepository;

    @Autowired
    TrainingLessonRepository lessonRepository;

    @Autowired
    TrainingLessonCompletionRepository completionRepository;

    @Test
    void 아이_토큰으로_내_이름과_지역과_초기_포인트_레벨을_받는다() throws Exception {
        Guardian guardian = guardianRepository.save(new Guardian("parent01", "encoded-password", "김보호"));
        Child child = childRepository.save(new Child(guardian, "김아이", "대구광역시 북구"));
        String token = jwtIssuer.issueAccessToken(child.getId(), Role.CHILD);

        mockMvc.perform(get("/api/children/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(child.getId()))
                .andExpect(jsonPath("$.name").value("김아이"))
                .andExpect(jsonPath("$.regionName").value("대구광역시 북구"))
                .andExpect(jsonPath("$.totalPoints").value(0))
                .andExpect(jsonPath("$.level").value(1))
                .andExpect(jsonPath("$.levelTitle").value("새싹 대원"))
                .andExpect(jsonPath("$.linkCode").doesNotExist());
    }

    @Test
    void 훈련_완료_기록이_있으면_누적_포인트와_계산된_레벨이_반영된다() throws Exception {
        Guardian guardian = guardianRepository.save(new Guardian("parent02", "encoded-password", "김보호"));
        Child child = childRepository.save(new Child(guardian, "이아이", "대구광역시 북구"));
        String token = jwtIssuer.issueAccessToken(child.getId(), Role.CHILD);
        List<TrainingLesson> lessons = lessonRepository.findAllByOrderBySectionIdAscStepAsc();
        completionRepository.save(new TrainingLessonCompletion(child, lessons.get(0), 15, Instant.now()));
        completionRepository.save(new TrainingLessonCompletion(child, lessons.get(1), 15, Instant.now()));
        completionRepository.save(new TrainingLessonCompletion(child, lessons.get(2), 15, Instant.now()));
        completionRepository.save(new TrainingLessonCompletion(child, lessons.get(3), 15, Instant.now()));

        mockMvc.perform(get("/api/children/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPoints").value(60))
                .andExpect(jsonPath("$.level").value(3))
                .andExpect(jsonPath("$.levelTitle").value("용감한 대원"));
    }

    @Test
    void 보호자_토큰이면_403_FORBIDDEN() throws Exception {
        String token = jwtIssuer.issueAccessToken(1L, Role.GUARDIAN);

        mockMvc.perform(get("/api/children/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void 토큰의_아이가_없으면_401_UNAUTHORIZED() throws Exception {
        String token = jwtIssuer.issueAccessToken(999_999L, Role.CHILD);

        mockMvc.perform(get("/api/children/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }
}
