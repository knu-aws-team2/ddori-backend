package com.knuawsteam2.backend.training;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class TrainingLessonServiceTest {

    ChildRepository childRepository;
    TrainingLessonRepository lessonRepository;
    TrainingLessonCompletionRepository completionRepository;
    TrainingQuestionRepository questionRepository;
    TrainingLessonService service;

    @BeforeEach
    void setUp() {
        childRepository = mock(ChildRepository.class);
        lessonRepository = mock(TrainingLessonRepository.class);
        completionRepository = mock(TrainingLessonCompletionRepository.class);
        questionRepository = mock(TrainingQuestionRepository.class);
        service = new TrainingLessonService(
                childRepository, lessonRepository, completionRepository, questionRepository, () -> new Random(42L));
    }

    private TrainingSection section(Long id, String code, String title, String group, int order) {
        TrainingSection section = new TrainingSection();
        ReflectionTestUtils.setField(section, "id", id);
        ReflectionTestUtils.setField(section, "code", code);
        ReflectionTestUtils.setField(section, "title", title);
        ReflectionTestUtils.setField(section, "disasterGroup", group);
        ReflectionTestUtils.setField(section, "displayOrder", order);
        return section;
    }

    private TrainingLesson lesson(Long id, TrainingSection section, int step, String title) {
        TrainingLesson lesson = new TrainingLesson(section, step, title, "주제 " + step);
        ReflectionTestUtils.setField(lesson, "id", id);
        return lesson;
    }

    private TrainingQuestion question(
            Long id,
            TrainingLesson lesson,
            int order,
            QuestionType type,
            String text,
            List<String> options,
            List<String> answer,
            String explanation) {
        TrainingQuestion q = new TrainingQuestion(
                lesson, order, type, text, options, answer, explanation, "earthquake.md", "원문 인용");
        ReflectionTestUtils.setField(q, "id", id);
        return q;
    }

    @Test
    void 아이가_없으면_UNAUTHORIZED() {
        when(childRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> service.getLesson(99L, 10L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHORIZED);
    }

    @Test
    void 레슨이_없으면_LESSON_NOT_FOUND() {
        when(childRepository.existsById(1L)).thenReturn(true);
        when(lessonRepository.findWithSectionById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getLesson(1L, 999L))
                .isInstanceOf(LessonNotFoundException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.LESSON_NOT_FOUND);
    }

    @Test
    void 잠긴_레슨을_조회하면_LESSON_LOCKED이고_문제를_조회하지_않는다() {
        TrainingSection eq = section(1L, "EARTHQUAKE", "지진 섹션", "지진", 1);
        TrainingLesson l1 = lesson(10L, eq, 1, "1단계");
        TrainingLesson l2 = lesson(11L, eq, 2, "2단계");

        when(childRepository.existsById(1L)).thenReturn(true);
        when(lessonRepository.findWithSectionById(11L)).thenReturn(Optional.of(l2));
        when(lessonRepository.findAllBySectionIdOrderByStepAsc(1L)).thenReturn(List.of(l1, l2));
        when(completionRepository.findCompletedLessonIdsByChildId(1L)).thenReturn(Set.of());

        assertThatThrownBy(() -> service.getLesson(1L, 11L))
                .isInstanceOf(LessonLockedException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.LESSON_LOCKED);
        verifyNoInteractions(questionRepository);
    }

    @Test
    void AVAILABLE_레슨은_문제와_정답_해설을_조회한다() {
        TrainingSection eq = section(1L, "EARTHQUAKE", "지진 섹션", "지진", 1);
        TrainingLesson l1 = lesson(10L, eq, 1, "집에서 흔들릴 때");
        TrainingQuestion q1 = question(
                100L, l1, 1, QuestionType.OX, "땅이 흔들리면 책상 밑으로 들어가요.", List.of("O", "X"), List.of("O"), "책상 밑이 안전해요.");
        TrainingQuestion q2 = question(
                101L,
                l1,
                2,
                QuestionType.MULTIPLE_CHOICE,
                "지진이 나면 ___ 밑으로 들어가요.",
                List.of("책상", "창문", "선반"),
                List.of("책상"),
                "튼튼한 책상 밑이 안전해요.");

        when(childRepository.existsById(1L)).thenReturn(true);
        when(lessonRepository.findWithSectionById(10L)).thenReturn(Optional.of(l1));
        when(lessonRepository.findAllBySectionIdOrderByStepAsc(1L)).thenReturn(List.of(l1));
        when(completionRepository.findCompletedLessonIdsByChildId(1L)).thenReturn(Set.of());
        when(questionRepository.findAllByLessonIdOrderByQuestionOrderAsc(10L)).thenReturn(List.of(q1, q2));

        TrainingLessonDetailResponse result = service.getLesson(1L, 10L);

        assertThat(result.id()).isEqualTo(10L);
        assertThat(result.sectionId()).isEqualTo(1L);
        assertThat(result.sectionCode()).isEqualTo("EARTHQUAKE");
        assertThat(result.step()).isEqualTo(1);
        assertThat(result.title()).isEqualTo("집에서 흔들릴 때");
        assertThat(result.status()).isEqualTo(LessonStatus.AVAILABLE);
        assertThat(result.questions()).hasSize(2);
        assertThat(result.questions().get(0).options()).containsExactly("O", "X");
        assertThat(result.questions().get(0).answer()).containsExactly("O");
        assertThat(result.questions().get(1).options()).containsExactlyInAnyOrder("책상", "창문", "선반");
        assertThat(result.questions().get(1).answer()).containsExactly("책상");
    }

    @Test
    void 완료한_레슨도_다시_풀기_위해_조회할_수_있다() {
        TrainingSection eq = section(1L, "EARTHQUAKE", "지진 섹션", "지진", 1);
        TrainingLesson l1 = lesson(10L, eq, 1, "1단계");
        TrainingLesson l2 = lesson(11L, eq, 2, "2단계");
        TrainingQuestion q1 = question(
                100L, l1, 1, QuestionType.OX, "문제", List.of("O", "X"), List.of("O"), "해설");

        when(childRepository.existsById(1L)).thenReturn(true);
        when(lessonRepository.findWithSectionById(10L)).thenReturn(Optional.of(l1));
        when(lessonRepository.findAllBySectionIdOrderByStepAsc(1L)).thenReturn(List.of(l1, l2));
        when(completionRepository.findCompletedLessonIdsByChildId(1L)).thenReturn(Set.of(10L));
        when(questionRepository.findAllByLessonIdOrderByQuestionOrderAsc(10L)).thenReturn(List.of(q1));

        TrainingLessonDetailResponse result = service.getLesson(1L, 10L);

        assertThat(result.status()).isEqualTo(LessonStatus.COMPLETED);
        assertThat(result.questions()).hasSize(1);
    }

    @Test
    void OX_보기는_섞지_않고_저장된_순서를_유지한다() {
        TrainingSection eq = section(1L, "EARTHQUAKE", "지진 섹션", "지진", 1);
        TrainingLesson l1 = lesson(10L, eq, 1, "1단계");
        TrainingQuestion ox = question(
                100L, l1, 1, QuestionType.OX, "문제", List.of("O", "X"), List.of("X"), "해설");
        stubSingleQuestionLesson(l1, ox);

        // 섞으면 보기 2개는 반드시 자리가 바뀌는 난수기로도 순서가 그대로여야 한다.
        TrainingQuestionResponse result = serviceWith(alwaysZeroRandom()).getLesson(1L, 10L).questions().getFirst();

        assertThat(result.options()).containsExactly("O", "X");
    }

    @Test
    void 객관식_보기는_섞어서_내려준다() {
        TrainingSection eq = section(1L, "EARTHQUAKE", "지진 섹션", "지진", 1);
        TrainingLesson l1 = lesson(10L, eq, 1, "1단계");
        TrainingQuestion choice = question(
                100L,
                l1,
                1,
                QuestionType.MULTIPLE_CHOICE,
                "문제",
                List.of("책상", "창문", "선반"),
                List.of("책상"),
                "해설");
        stubSingleQuestionLesson(l1, choice);

        // nextInt가 늘 0이면 Collections.shuffle은 [책상, 창문, 선반]을 [창문, 선반, 책상]으로 만든다.
        TrainingQuestionResponse result = serviceWith(alwaysZeroRandom()).getLesson(1L, 10L).questions().getFirst();

        assertThat(result.options()).containsExactly("창문", "선반", "책상");
        assertThat(result.answer()).containsExactly("책상");
    }

    private void stubSingleQuestionLesson(TrainingLesson lesson, TrainingQuestion question) {
        when(childRepository.existsById(1L)).thenReturn(true);
        when(lessonRepository.findWithSectionById(lesson.getId())).thenReturn(Optional.of(lesson));
        when(lessonRepository.findAllBySectionIdOrderByStepAsc(lesson.getSection().getId())).thenReturn(List.of(lesson));
        when(completionRepository.findCompletedLessonIdsByChildId(1L)).thenReturn(Set.of());
        when(questionRepository.findAllByLessonIdOrderByQuestionOrderAsc(lesson.getId())).thenReturn(List.of(question));
    }

    private TrainingLessonService serviceWith(RandomGenerator random) {
        return new TrainingLessonService(
                childRepository, lessonRepository, completionRepository, questionRepository, () -> random);
    }

    private static RandomGenerator alwaysZeroRandom() {
        return new RandomGenerator() {
            @Override
            public long nextLong() {
                return 0L;
            }

            @Override
            public int nextInt(int bound) {
                return 0;
            }
        };
    }

    @Test
    void 순서_맞추기_보기는_셔플이_정답과_같아져도_다른_순서로_내려준다() {
        // Collections.shuffle이 항상 제자리 교환만 하도록 bound - 1을 돌려주는 난수 생성기
        RandomGenerator identityShuffleRandom = new RandomGenerator() {
            @Override
            public long nextLong() {
                return 0L;
            }

            @Override
            public int nextInt(int bound) {
                return bound - 1;
            }
        };
        TrainingLessonService deterministicService = new TrainingLessonService(
                childRepository, lessonRepository, completionRepository, questionRepository, () -> identityShuffleRandom);

        TrainingSection eq = section(1L, "EARTHQUAKE", "지진 섹션", "지진", 1);
        TrainingLesson l1 = lesson(10L, eq, 1, "1단계");
        List<String> correctOrder = List.of("책상 밑으로 들어가요", "계단으로 밖으로 나가요", "넓은 곳으로 가요");
        TrainingQuestion ordering = question(
                100L, l1, 1, QuestionType.ORDERING, "순서를 맞춰요", correctOrder, correctOrder, "해설");

        when(childRepository.existsById(1L)).thenReturn(true);
        when(lessonRepository.findWithSectionById(10L)).thenReturn(Optional.of(l1));
        when(lessonRepository.findAllBySectionIdOrderByStepAsc(1L)).thenReturn(List.of(l1));
        when(completionRepository.findCompletedLessonIdsByChildId(1L)).thenReturn(Set.of());
        when(questionRepository.findAllByLessonIdOrderByQuestionOrderAsc(10L)).thenReturn(List.of(ordering));

        TrainingQuestionResponse result = deterministicService.getLesson(1L, 10L).questions().getFirst();

        assertThat(result.answer()).containsExactlyElementsOf(correctOrder);
        assertThat(result.options()).containsExactlyInAnyOrderElementsOf(correctOrder);
        assertThat(result.options()).isNotEqualTo(correctOrder);
    }
}
