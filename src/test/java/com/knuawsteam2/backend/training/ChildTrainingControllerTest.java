package com.knuawsteam2.backend.training;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.account.Guardian;
import com.knuawsteam2.backend.account.GuardianRepository;
import com.knuawsteam2.backend.global.security.JwtIssuer;
import com.knuawsteam2.backend.global.security.Role;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class ChildTrainingControllerTest {

    static final String SECTIONS_URL = "/api/children/me/training/sections";
    static final String LESSON_URL_TEMPLATE = "/api/children/me/training/lessons/{lessonId}";

    private final ObjectMapper objectMapper = new ObjectMapper();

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

    @Test
    void AVAILABLE_레슨을_조회하면_문제_4개와_정답_해설이_순서대로_나온다() throws Exception {
        TrainingSection earthquake = sectionRepository.findByCode("EARTHQUAKE").orElseThrow();
        TrainingLesson lesson1 = lessonRepository.findAllBySectionIdOrderByStepAsc(earthquake.getId()).getFirst();

        mockMvc.perform(get(LESSON_URL_TEMPLATE, lesson1.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(lesson1.getId()))
                .andExpect(jsonPath("$.sectionId").value(earthquake.getId()))
                .andExpect(jsonPath("$.sectionCode").value("EARTHQUAKE"))
                .andExpect(jsonPath("$.step").value(1))
                .andExpect(jsonPath("$.title").value("집에서 흔들릴 때"))
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.topic").doesNotExist())
                .andExpect(jsonPath("$.questions.length()").value(4))
                .andExpect(jsonPath("$.questions[0].questionOrder").value(1))
                .andExpect(jsonPath("$.questions[0].type").value("OX"))
                .andExpect(jsonPath("$.questions[0].options[0]").value("O"))
                .andExpect(jsonPath("$.questions[0].options[1]").value("X"))
                .andExpect(jsonPath("$.questions[0].answer[0]").value("O"))
                .andExpect(jsonPath("$.questions[0].explanation").isNotEmpty())
                .andExpect(jsonPath("$.questions[0].sourceId").doesNotExist())
                .andExpect(jsonPath("$.questions[0].sourceQuote").doesNotExist())
                .andExpect(jsonPath("$.questions[1].questionOrder").value(2))
                .andExpect(jsonPath("$.questions[2].questionOrder").value(3))
                .andExpect(jsonPath("$.questions[2].type").value("MULTIPLE_CHOICE"))
                .andExpect(jsonPath("$.questions[3].questionOrder").value(4));
    }

    @Test
    void 잠긴_레슨을_직접_조회하면_403_LESSON_LOCKED() throws Exception {
        TrainingSection earthquake = sectionRepository.findByCode("EARTHQUAKE").orElseThrow();
        TrainingLesson lesson2 = lessonRepository.findAllBySectionIdOrderByStepAsc(earthquake.getId()).get(1);

        mockMvc.perform(get(LESSON_URL_TEMPLATE, lesson2.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("LESSON_LOCKED"));
    }

    @Test
    void 앞_단계를_완료하면_다음_레슨과_완료한_레슨_모두_조회할_수_있고_순서_맞추기_보기는_정답과_다르다() throws Exception {
        TrainingSection earthquake = sectionRepository.findByCode("EARTHQUAKE").orElseThrow();
        List<TrainingLesson> lessons = lessonRepository.findAllBySectionIdOrderByStepAsc(earthquake.getId());
        TrainingLesson lesson1 = lessons.get(0);
        TrainingLesson lesson2 = lessons.get(1);
        completionRepository.save(new TrainingLessonCompletion(child, lesson1, Instant.now()));

        // 완료한 1단계도 다시 풀기 위해 조회 가능
        mockMvc.perform(get(LESSON_URL_TEMPLATE, lesson1.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.questions.length()").value(4));

        // 해금된 2단계 조회 (4번 문항이 ORDERING)
        MvcResult result = mockMvc.perform(get(LESSON_URL_TEMPLATE, lesson2.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.questions.length()").value(4))
                .andExpect(jsonPath("$.questions[3].type").value("ORDERING"))
                .andReturn();

        JsonNode orderingQuestion = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("questions")
                .get(3);
        List<String> options = toStringList(orderingQuestion.get("options"));
        List<String> answer = toStringList(orderingQuestion.get("answer"));

        assertThat(answer).containsExactly("책상 밑으로 들어가요", "계단으로 밖으로 나가요", "넓은 곳으로 가요");
        assertThat(options).containsExactlyInAnyOrderElementsOf(answer);
        assertThat(options).isNotEqualTo(answer);
    }

    @Test
    void 다른_아이의_완료_기록으로는_잠긴_레슨을_조회할_수_없다() throws Exception {
        Child other = childRepository.save(new Child(guardian, "이아이", "대구광역시 북구"));
        TrainingSection earthquake = sectionRepository.findByCode("EARTHQUAKE").orElseThrow();
        List<TrainingLesson> lessons = lessonRepository.findAllBySectionIdOrderByStepAsc(earthquake.getId());
        completionRepository.save(new TrainingLessonCompletion(other, lessons.get(0), Instant.now()));

        mockMvc.perform(get(LESSON_URL_TEMPLATE, lessons.get(1).getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("LESSON_LOCKED"));
    }

    @Test
    void 없는_레슨을_조회하면_404_LESSON_NOT_FOUND() throws Exception {
        mockMvc.perform(get(LESSON_URL_TEMPLATE, 999_999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("LESSON_NOT_FOUND"));
    }

    @Test
    void 레슨_조회에서_보호자와_관리자_토큰은_403_FORBIDDEN() throws Exception {
        TrainingSection earthquake = sectionRepository.findByCode("EARTHQUAKE").orElseThrow();
        TrainingLesson lesson1 = lessonRepository.findAllBySectionIdOrderByStepAsc(earthquake.getId()).getFirst();
        String guardianToken = jwtIssuer.issueAccessToken(guardian.getId(), Role.GUARDIAN);
        String adminToken = jwtIssuer.issueAccessToken(1L, Role.ADMIN);

        mockMvc.perform(get(LESSON_URL_TEMPLATE, lesson1.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(get(LESSON_URL_TEMPLATE, lesson1.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void 레슨_조회에서_토큰이_없거나_아이가_없으면_401_UNAUTHORIZED() throws Exception {
        TrainingSection earthquake = sectionRepository.findByCode("EARTHQUAKE").orElseThrow();
        TrainingLesson lesson1 = lessonRepository.findAllBySectionIdOrderByStepAsc(earthquake.getId()).getFirst();
        String missingChildToken = jwtIssuer.issueAccessToken(999_999L, Role.CHILD);

        mockMvc.perform(get(LESSON_URL_TEMPLATE, lesson1.getId()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(get(LESSON_URL_TEMPLATE, lesson1.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + missingChildToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    private List<String> toStringList(JsonNode arrayNode) {
        List<String> values = new ArrayList<>(arrayNode.size());
        arrayNode.forEach(node -> values.add(node.asText()));
        return values;
    }
}
