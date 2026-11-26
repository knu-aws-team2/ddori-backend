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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class ChildTrainingControllerTest {

    static final String SECTIONS_URL = "/api/children/me/training/sections";
    static final String LESSON_URL_TEMPLATE = "/api/children/me/training/lessons/{lessonId}";
    static final String COMPLETION_URL_TEMPLATE = "/api/children/me/training/lessons/{lessonId}/completion";

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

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
    TrainingQuestionRepository questionRepository;

    @Autowired
    TrainingLessonCompletionRepository completionRepository;

    @Autowired
    TrainingWrongAnswerRepository wrongAnswerRepository;

    @Autowired
    ChildBadgeRepository childBadgeRepository;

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
                .andExpect(jsonPath("$[0].lessons[0].isNew").value(false))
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
        completionRepository.save(new TrainingLessonCompletion(child, lessons.getFirst(), 10, Instant.now()));

        mockMvc.perform(get(SECTIONS_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("EARTHQUAKE"))
                .andExpect(jsonPath("$[0].completedLessonCount").value(1))
                .andExpect(jsonPath("$[0].totalLessonCount").value(2))
                .andExpect(jsonPath("$[0].lessons[0].status").value("COMPLETED"))
                .andExpect(jsonPath("$[0].lessons[1].status").value("AVAILABLE"));
    }

    @Test
    void 섹션을_다_끝낸_뒤_더해진_레슨은_isNew가_true로_나간다() throws Exception {
        TrainingSection earthquake = sectionRepository.findByCode("EARTHQUAKE").orElseThrow();
        List<TrainingLesson> lessons = lessonRepository.findAllBySectionIdOrderByStepAsc(earthquake.getId());
        // 시드 레슨 2개를 끝낸 뒤 관리자가 레슨 3을 더한다.
        // 시드 레슨의 created_at은 테스트 컨테이너에서 마이그레이션이 돈 시각이라, 완료 시각은 그보다 뒤인 지금으로 둔다.
        // 레슨 3의 created_at은 완료 기록을 저장한 다음 시각이므로 완료 시각보다 늦다.
        Instant finishedAt = Instant.now();
        for (TrainingLesson lesson : lessons) {
            completionRepository.save(new TrainingLessonCompletion(child, lesson, 10, finishedAt));
        }
        lessonRepository.saveAndFlush(new TrainingLesson(earthquake, 3, "학교에서 흔들릴 때", "학교에서 지진이 났을 때"));

        mockMvc.perform(get(SECTIONS_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].lessons[1].status").value("COMPLETED"))
                .andExpect(jsonPath("$[0].lessons[1].isNew").value(false))
                .andExpect(jsonPath("$[0].lessons[2].status").value("AVAILABLE"))
                .andExpect(jsonPath("$[0].lessons[2].isNew").value(true))
                .andExpect(jsonPath("$[0].lessons[2].new").doesNotExist());
    }

    @Test
    void 다른_아이의_완료_기록은_내_학습_경로에_영향을_주지_않는다() throws Exception {
        Child other = childRepository.save(new Child(guardian, "이아이", "대구광역시 북구"));
        TrainingSection earthquake = sectionRepository.findByCode("EARTHQUAKE").orElseThrow();
        List<TrainingLesson> lessons = lessonRepository.findAllBySectionIdOrderByStepAsc(earthquake.getId());
        completionRepository.save(new TrainingLessonCompletion(other, lessons.getFirst(), 10, Instant.now()));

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
        completionRepository.save(new TrainingLessonCompletion(child, lesson1, 10, Instant.now()));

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

        JsonNode orderingQuestion = jsonMapper.readTree(result.getResponse().getContentAsString())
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
        completionRepository.save(new TrainingLessonCompletion(other, lessons.get(0), 10, Instant.now()));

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

    @Test
    void 첫_레슨을_오답_없이_완료하면_15포인트와_준비_새싹_배지를_받고_다음_레슨이_해금된다() throws Exception {
        TrainingSection earthquake = sectionRepository.findByCode("EARTHQUAKE").orElseThrow();
        List<TrainingLesson> lessons = lessonRepository.findAllBySectionIdOrderByStepAsc(earthquake.getId());
        TrainingLesson lesson1 = lessons.get(0);
        TrainingLesson lesson2 = lessons.get(1);

        mockMvc.perform(post(COMPLETION_URL_TEMPLATE, lesson1.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wrongQuestionIds": []}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lessonId").value(lesson1.getId()))
                .andExpect(jsonPath("$.alreadyCompleted").value(false))
                .andExpect(jsonPath("$.pointsEarned").value(15))
                .andExpect(jsonPath("$.totalPoints").value(15))
                .andExpect(jsonPath("$.level").value(1))
                .andExpect(jsonPath("$.levelTitle").value("새싹 대원"))
                .andExpect(jsonPath("$.leveledUp").value(false))
                .andExpect(jsonPath("$.nextLessonId").value(lesson2.getId()))
                .andExpect(jsonPath("$.newBadge.code").value("FIRST_TRAINING"))
                .andExpect(jsonPath("$.newBadge.name").value("준비 새싹"))
                .andExpect(jsonPath("$.newBadge.sectionId").doesNotExist());

        // 학습 경로에 완료와 다음 단계 해금이 반영된다.
        mockMvc.perform(get(SECTIONS_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].completedLessonCount").value(1))
                .andExpect(jsonPath("$[0].lessons[0].status").value("COMPLETED"))
                .andExpect(jsonPath("$[0].lessons[1].status").value("AVAILABLE"));

        assertThat(wrongAnswerRepository.findAllByChildIdOrderByLastWrongAtDesc(child.getId())).isEmpty();
    }

    @Test
    void 오답_수에_따른_차등_포인트와_30P_레벨업과_오답_누적이_동작한다() throws Exception {
        TrainingSection earthquake = sectionRepository.findByCode("EARTHQUAKE").orElseThrow();
        List<TrainingLesson> eqLessons = lessonRepository.findAllBySectionIdOrderByStepAsc(earthquake.getId());
        TrainingSection water = sectionRepository.findByCode("WATER").orElseThrow();
        TrainingLesson waterLesson1 = lessonRepository.findAllBySectionIdOrderByStepAsc(water.getId()).getFirst();

        List<TrainingQuestion> eq2Questions = questionRepository.findAllByLessonIdOrderByQuestionOrderAsc(eqLessons.get(1).getId());
        List<TrainingQuestion> waterQuestions = questionRepository.findAllByLessonIdOrderByQuestionOrderAsc(waterLesson1.getId());

        // 1회차: 지진 1단계, 오답 0개 -> 15P (총 15P, LV.1)
        mockMvc.perform(post(COMPLETION_URL_TEMPLATE, eqLessons.get(0).getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wrongQuestionIds": []}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pointsEarned").value(15))
                .andExpect(jsonPath("$.totalPoints").value(15))
                .andExpect(jsonPath("$.leveledUp").value(false));

        // 2회차: 지진 2단계, 중복 포함된 오답 1개 -> 중복 제거돼 1개 취급, 10P (총 25P, LV.1, 섹션 끝이라 nextLessonId null)
        Long eq2Q1 = eq2Questions.get(0).getId();
        mockMvc.perform(post(COMPLETION_URL_TEMPLATE, eqLessons.get(1).getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wrongQuestionIds": [%d, %d]}
                                """.formatted(eq2Q1, eq2Q1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pointsEarned").value(10))
                .andExpect(jsonPath("$.totalPoints").value(25))
                .andExpect(jsonPath("$.level").value(1))
                .andExpect(jsonPath("$.leveledUp").value(false))
                .andExpect(jsonPath("$.nextLessonId").doesNotExist())
                .andExpect(jsonPath("$.newBadge").doesNotExist());

        // 3회차: 비와 물 1단계, 오답 2개 -> 8P (총 33P, LV.2 꼬마 대원 레벨업!)
        Long waterQ1 = waterQuestions.get(0).getId();
        Long waterQ2 = waterQuestions.get(1).getId();
        mockMvc.perform(post(COMPLETION_URL_TEMPLATE, waterLesson1.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wrongQuestionIds": [%d, %d]}
                                """.formatted(waterQ1, waterQ2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pointsEarned").value(8))
                .andExpect(jsonPath("$.totalPoints").value(33))
                .andExpect(jsonPath("$.level").value(2))
                .andExpect(jsonPath("$.levelTitle").value("꼬마 대원"))
                .andExpect(jsonPath("$.leveledUp").value(true))
                .andExpect(jsonPath("$.newBadge").doesNotExist());

        List<TrainingWrongAnswer> wrongAnswers = wrongAnswerRepository.findAllByChildIdOrderByLastWrongAtDesc(child.getId());
        assertThat(wrongAnswers).hasSize(3);
        assertThat(wrongAnswers).allSatisfy(wa -> assertThat(wa.getWrongCount()).isEqualTo(1));
    }

    @Test
    void 섹션_레슨을_3개_완료하면_재난_배지를_받고_4번째_레슨을_완료해도_중복_지급되지_않는다() throws Exception {
        TrainingSection earthquake = sectionRepository.findByCode("EARTHQUAKE").orElseThrow();
        TrainingLesson lesson3 = lessonRepository.saveAndFlush(new TrainingLesson(earthquake, 3, "학교에서 흔들릴 때", "학교 지진 대피"));
        TrainingLesson lesson4 = lessonRepository.saveAndFlush(new TrainingLesson(earthquake, 4, "대피한 뒤", "지진 대피 후 행동"));
        List<TrainingLesson> lessons = lessonRepository.findAllBySectionIdOrderByStepAsc(earthquake.getId());

        // 1단계 -> 준비 새싹
        mockMvc.perform(post(COMPLETION_URL_TEMPLATE, lessons.get(0).getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wrongQuestionIds": []}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newBadge.code").value("FIRST_TRAINING"));

        // 2단계 -> 배지 없음, nextLessonId = lesson3
        mockMvc.perform(post(COMPLETION_URL_TEMPLATE, lessons.get(1).getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wrongQuestionIds": []}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nextLessonId").value(lesson3.getId()))
                .andExpect(jsonPath("$.newBadge").doesNotExist());

        // 3단계 -> 튼튼 거북이 획득, nextLessonId = lesson4
        mockMvc.perform(post(COMPLETION_URL_TEMPLATE, lesson3.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wrongQuestionIds": []}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nextLessonId").value(lesson4.getId()))
                .andExpect(jsonPath("$.newBadge.code").value("EARTHQUAKE_MASTER"))
                .andExpect(jsonPath("$.newBadge.name").value("튼튼 거북이"))
                .andExpect(jsonPath("$.newBadge.sectionId").value(earthquake.getId()));

        // 4단계 -> 이미 배지 보유, 중복 미지급, 섹션 끝이라 nextLessonId null
        mockMvc.perform(post(COMPLETION_URL_TEMPLATE, lesson4.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wrongQuestionIds": []}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nextLessonId").doesNotExist())
                .andExpect(jsonPath("$.newBadge").doesNotExist());

        assertThat(childBadgeRepository.findAllWithBadgeByChildId(child.getId()))
                .extracting(cb -> cb.getBadge().getCode())
                .containsExactly("FIRST_TRAINING", "EARTHQUAKE_MASTER");
    }

    @Test
    void 이미_완료한_레슨을_다시_완료하면_포인트는_0이고_복습_오답은_누적된다() throws Exception {
        TrainingSection earthquake = sectionRepository.findByCode("EARTHQUAKE").orElseThrow();
        List<TrainingLesson> lessons = lessonRepository.findAllBySectionIdOrderByStepAsc(earthquake.getId());
        TrainingLesson lesson1 = lessons.get(0);
        TrainingLesson lesson2 = lessons.get(1);
        List<TrainingQuestion> questions = questionRepository.findAllByLessonIdOrderByQuestionOrderAsc(lesson1.getId());
        Long q1 = questions.get(0).getId();
        Long q2 = questions.get(1).getId();

        // 최초 완료: q1 오답 -> 10P
        mockMvc.perform(post(COMPLETION_URL_TEMPLATE, lesson1.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wrongQuestionIds": [%d]}
                                """.formatted(q1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alreadyCompleted").value(false))
                .andExpect(jsonPath("$.pointsEarned").value(10))
                .andExpect(jsonPath("$.totalPoints").value(10));

        // 재완료(복습): q1 재오답 + q2 신규 오답 -> 0P, totalPoints 10 유지, newBadge null
        mockMvc.perform(post(COMPLETION_URL_TEMPLATE, lesson1.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wrongQuestionIds": [%d, %d]}
                                """.formatted(q1, q2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alreadyCompleted").value(true))
                .andExpect(jsonPath("$.pointsEarned").value(0))
                .andExpect(jsonPath("$.totalPoints").value(10))
                .andExpect(jsonPath("$.leveledUp").value(false))
                .andExpect(jsonPath("$.nextLessonId").value(lesson2.getId()))
                .andExpect(jsonPath("$.newBadge").doesNotExist());

        List<TrainingWrongAnswer> wrongAnswers = wrongAnswerRepository.findAllByChildIdOrderByLastWrongAtDesc(child.getId());
        assertThat(wrongAnswers).hasSize(2);
        assertThat(wrongAnswers).filteredOn(wa -> wa.getQuestion().getId().equals(q1))
                .singleElement()
                .satisfies(wa -> assertThat(wa.getWrongCount()).isEqualTo(2));
        assertThat(wrongAnswers).filteredOn(wa -> wa.getQuestion().getId().equals(q2))
                .singleElement()
                .satisfies(wa -> assertThat(wa.getWrongCount()).isEqualTo(1));
    }

    @Test
    void 잠긴_레슨이나_없는_레슨을_완료하려고_하면_에러가_난다() throws Exception {
        TrainingSection earthquake = sectionRepository.findByCode("EARTHQUAKE").orElseThrow();
        TrainingLesson lesson2 = lessonRepository.findAllBySectionIdOrderByStepAsc(earthquake.getId()).get(1);

        mockMvc.perform(post(COMPLETION_URL_TEMPLATE, lesson2.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wrongQuestionIds": []}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("LESSON_LOCKED"));

        mockMvc.perform(post(COMPLETION_URL_TEMPLATE, 999_999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wrongQuestionIds": []}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("LESSON_NOT_FOUND"));
    }

    @Test
    void 다른_레슨의_문제_id나_잘못된_오답_목록을_보내면_400_INVALID_INPUT() throws Exception {
        TrainingSection earthquake = sectionRepository.findByCode("EARTHQUAKE").orElseThrow();
        List<TrainingLesson> lessons = lessonRepository.findAllBySectionIdOrderByStepAsc(earthquake.getId());
        TrainingLesson lesson1 = lessons.get(0);
        Long lesson2QuestionId = questionRepository.findAllByLessonIdOrderByQuestionOrderAsc(lessons.get(1).getId())
                .getFirst()
                .getId();

        // 다른 레슨의 문제 id
        mockMvc.perform(post(COMPLETION_URL_TEMPLATE, lesson1.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wrongQuestionIds": [%d]}
                                """.formatted(lesson2QuestionId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        // wrongQuestionIds 누락
        mockMvc.perform(post(COMPLETION_URL_TEMPLATE, lesson1.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        // null 요소 포함
        mockMvc.perform(post(COMPLETION_URL_TEMPLATE, lesson1.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wrongQuestionIds": [null]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    void 레슨_완료_요청이_JSON_형식에_맞지_않으면_400_INVALID_REQUEST_BODY() throws Exception {
        TrainingSection earthquake = sectionRepository.findByCode("EARTHQUAKE").orElseThrow();
        TrainingLesson lesson1 = lessonRepository.findAllBySectionIdOrderByStepAsc(earthquake.getId()).getFirst();

        for (String body : List.of("", "{\"wrongQuestionIds\": \"abc\"}", "{\"wrongQuestionIds\": [\"x\"]}", "{")) {
            mockMvc.perform(post(COMPLETION_URL_TEMPLATE, lesson1.getId())
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + childToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST_BODY"));
        }
    }

    @Test
    void 레슨_완료에서_권한과_인증을_검사한다() throws Exception {
        TrainingSection earthquake = sectionRepository.findByCode("EARTHQUAKE").orElseThrow();
        TrainingLesson lesson1 = lessonRepository.findAllBySectionIdOrderByStepAsc(earthquake.getId()).getFirst();
        String guardianToken = jwtIssuer.issueAccessToken(guardian.getId(), Role.GUARDIAN);
        String adminToken = jwtIssuer.issueAccessToken(1L, Role.ADMIN);
        String missingChildToken = jwtIssuer.issueAccessToken(999_999L, Role.CHILD);

        mockMvc.perform(post(COMPLETION_URL_TEMPLATE, lesson1.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wrongQuestionIds": []}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(post(COMPLETION_URL_TEMPLATE, lesson1.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + missingChildToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wrongQuestionIds": []}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(post(COMPLETION_URL_TEMPLATE, lesson1.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardianToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wrongQuestionIds": []}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(post(COMPLETION_URL_TEMPLATE, lesson1.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wrongQuestionIds": []}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    private List<String> toStringList(JsonNode arrayNode) {
        List<String> values = new ArrayList<>(arrayNode.size());
        arrayNode.forEach(node -> values.add(node.asString()));
        return values;
    }
}
