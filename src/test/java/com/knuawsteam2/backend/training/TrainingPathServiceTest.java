package com.knuawsteam2.backend.training;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class TrainingPathServiceTest {

    ChildRepository childRepository;
    TrainingSectionRepository sectionRepository;
    TrainingLessonRepository lessonRepository;
    TrainingLessonCompletionRepository completionRepository;
    TrainingPathService service;

    @BeforeEach
    void setUp() {
        childRepository = mock(ChildRepository.class);
        sectionRepository = mock(TrainingSectionRepository.class);
        lessonRepository = mock(TrainingLessonRepository.class);
        completionRepository = mock(TrainingLessonCompletionRepository.class);
        service = new TrainingPathService(childRepository, sectionRepository, lessonRepository, completionRepository);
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

    private TrainingLesson lesson(Long id, TrainingSection section, int step, Instant createdAt) {
        TrainingLesson lesson = lesson(id, section, step, step + "단계");
        ReflectionTestUtils.setField(lesson, "createdAt", createdAt);
        return lesson;
    }

    /** 아이 1L의 학습 경로 조회에 필요한 저장소 응답을 한 번에 정한다. */
    private void given(
            List<TrainingSection> sections,
            List<TrainingLesson> lessons,
            Set<Long> completedLessonIds,
            List<SectionLastCompletion> lastCompletions) {
        when(childRepository.existsById(1L)).thenReturn(true);
        when(sectionRepository.findAllByOrderByDisplayOrderAsc()).thenReturn(sections);
        when(lessonRepository.findAllByOrderBySectionIdAscStepAsc()).thenReturn(lessons);
        when(completionRepository.findCompletedLessonIdsByChildId(1L)).thenReturn(completedLessonIds);
        when(completionRepository.findLastCompletionsByChildId(1L)).thenReturn(lastCompletions);
    }

    @Test
    void 아이가_없으면_UNAUTHORIZED() {
        when(childRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> service.getSections(99L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHORIZED);
    }

    @Test
    void 아무것도_완료하지_않으면_첫_레슨만_AVAILABLE이고_나머지는_LOCKED() {
        TrainingSection eq = section(1L, "EARTHQUAKE", "지진 섹션", "지진", 1);
        TrainingLesson l1 = lesson(10L, eq, 1, "1단계");
        TrainingLesson l2 = lesson(11L, eq, 2, "2단계");
        TrainingLesson l3 = lesson(12L, eq, 3, "3단계");

        when(childRepository.existsById(1L)).thenReturn(true);
        when(sectionRepository.findAllByOrderByDisplayOrderAsc()).thenReturn(List.of(eq));
        when(lessonRepository.findAllByOrderBySectionIdAscStepAsc()).thenReturn(List.of(l1, l2, l3));
        when(completionRepository.findCompletedLessonIdsByChildId(1L)).thenReturn(Set.of());

        List<TrainingSectionResponse> result = service.getSections(1L);

        assertThat(result).hasSize(1);
        TrainingSectionResponse s = result.getFirst();
        assertThat(s.completedLessonCount()).isZero();
        assertThat(s.totalLessonCount()).isEqualTo(3);
        assertThat(s.lessons()).extracting(TrainingLessonSummaryResponse::status)
                .containsExactly(LessonStatus.AVAILABLE, LessonStatus.LOCKED, LessonStatus.LOCKED);
    }

    @Test
    void 첫_레슨을_완료하면_다음_레슨이_AVAILABLE이_된다() {
        TrainingSection eq = section(1L, "EARTHQUAKE", "지진 섹션", "지진", 1);
        TrainingLesson l1 = lesson(10L, eq, 1, "1단계");
        TrainingLesson l2 = lesson(11L, eq, 2, "2단계");
        TrainingLesson l3 = lesson(12L, eq, 3, "3단계");

        when(childRepository.existsById(1L)).thenReturn(true);
        when(sectionRepository.findAllByOrderByDisplayOrderAsc()).thenReturn(List.of(eq));
        when(lessonRepository.findAllByOrderBySectionIdAscStepAsc()).thenReturn(List.of(l1, l2, l3));
        when(completionRepository.findCompletedLessonIdsByChildId(1L)).thenReturn(Set.of(10L));

        TrainingSectionResponse s = service.getSections(1L).getFirst();

        assertThat(s.completedLessonCount()).isEqualTo(1);
        assertThat(s.totalLessonCount()).isEqualTo(3);
        assertThat(s.lessons()).extracting(TrainingLessonSummaryResponse::status)
                .containsExactly(LessonStatus.COMPLETED, LessonStatus.AVAILABLE, LessonStatus.LOCKED);
    }

    @Test
    void 모든_레슨을_완료하면_전부_COMPLETED이고_진행률이_가득_찬다() {
        TrainingSection eq = section(1L, "EARTHQUAKE", "지진 섹션", "지진", 1);
        TrainingLesson l1 = lesson(10L, eq, 1, "1단계");
        TrainingLesson l2 = lesson(11L, eq, 2, "2단계");

        when(childRepository.existsById(1L)).thenReturn(true);
        when(sectionRepository.findAllByOrderByDisplayOrderAsc()).thenReturn(List.of(eq));
        when(lessonRepository.findAllByOrderBySectionIdAscStepAsc()).thenReturn(List.of(l1, l2));
        when(completionRepository.findCompletedLessonIdsByChildId(1L)).thenReturn(Set.of(10L, 11L));

        TrainingSectionResponse s = service.getSections(1L).getFirst();

        assertThat(s.completedLessonCount()).isEqualTo(2);
        assertThat(s.totalLessonCount()).isEqualTo(2);
        assertThat(s.lessons()).extracting(TrainingLessonSummaryResponse::status)
                .containsExactly(LessonStatus.COMPLETED, LessonStatus.COMPLETED);
    }

    @Test
    void 레슨이_없는_섹션은_진행률_0과_빈_목록을_돌려준다() {
        TrainingSection eq = section(1L, "EARTHQUAKE", "지진 섹션", "지진", 1);

        when(childRepository.existsById(1L)).thenReturn(true);
        when(sectionRepository.findAllByOrderByDisplayOrderAsc()).thenReturn(List.of(eq));
        when(lessonRepository.findAllByOrderBySectionIdAscStepAsc()).thenReturn(List.of());
        when(completionRepository.findCompletedLessonIdsByChildId(1L)).thenReturn(Set.of());

        TrainingSectionResponse s = service.getSections(1L).getFirst();

        assertThat(s.completedLessonCount()).isZero();
        assertThat(s.totalLessonCount()).isZero();
        assertThat(s.lessons()).isEmpty();
    }

    @Test
    void 뒤쪽_레슨만_완료된_경우에도_가장_앞선_미완료_레슨이_AVAILABLE이다() {
        TrainingSection eq = section(1L, "EARTHQUAKE", "지진 섹션", "지진", 1);
        TrainingLesson l1 = lesson(10L, eq, 1, "1단계");
        TrainingLesson l2 = lesson(11L, eq, 2, "2단계");
        TrainingLesson l3 = lesson(12L, eq, 3, "3단계");

        when(childRepository.existsById(1L)).thenReturn(true);
        when(sectionRepository.findAllByOrderByDisplayOrderAsc()).thenReturn(List.of(eq));
        when(lessonRepository.findAllByOrderBySectionIdAscStepAsc()).thenReturn(List.of(l1, l2, l3));
        when(completionRepository.findCompletedLessonIdsByChildId(1L)).thenReturn(Set.of(11L));

        TrainingSectionResponse s = service.getSections(1L).getFirst();

        assertThat(s.completedLessonCount()).isEqualTo(1);
        assertThat(s.lessons()).extracting(TrainingLessonSummaryResponse::status)
                .containsExactly(LessonStatus.AVAILABLE, LessonStatus.COMPLETED, LessonStatus.LOCKED);
    }

    // 새 레슨(isNew) 판단. 시각은 T0 < T1 < ... 순서다.
    static final Instant T0 = Instant.parse("2026-11-20T00:00:00Z");
    static final Instant T1 = Instant.parse("2026-11-21T00:00:00Z");
    static final Instant T2 = Instant.parse("2026-11-22T00:00:00Z");
    static final Instant T3 = Instant.parse("2026-11-23T00:00:00Z");
    static final Instant T4 = Instant.parse("2026-11-24T00:00:00Z");

    @Test
    void 섹션에서_끝낸_레슨이_없으면_새_레슨이_없다() {
        TrainingSection eq = section(1L, "EARTHQUAKE", "지진 섹션", "지진", 1);
        given(List.of(eq), List.of(lesson(10L, eq, 1, T0), lesson(11L, eq, 2, T1)), Set.of(), List.of());

        TrainingSectionResponse s = service.getSections(1L).getFirst();

        assertThat(s.lessons()).extracting(TrainingLessonSummaryResponse::isNew).containsExactly(false, false);
    }

    @Test
    void 하던_중이면_다음_레슨은_새_레슨이_아니다() {
        TrainingSection eq = section(1L, "EARTHQUAKE", "지진 섹션", "지진", 1);
        given(List.of(eq),
                List.of(lesson(10L, eq, 1, T0), lesson(11L, eq, 2, T0), lesson(12L, eq, 3, T0)),
                Set.of(10L),
                List.of(new SectionLastCompletion(1L, T1)));

        TrainingSectionResponse s = service.getSections(1L).getFirst();

        assertThat(s.lessons()).extracting(TrainingLessonSummaryResponse::isNew).containsExactly(false, false, false);
    }

    @Test
    void 섹션을_다_끝낸_뒤_더해진_레슨은_새_레슨이다() {
        TrainingSection eq = section(1L, "EARTHQUAKE", "지진 섹션", "지진", 1);
        given(List.of(eq),
                List.of(lesson(10L, eq, 1, T0), lesson(11L, eq, 2, T0), lesson(12L, eq, 3, T2)),
                Set.of(10L, 11L),
                List.of(new SectionLastCompletion(1L, T1)));

        TrainingSectionResponse s = service.getSections(1L).getFirst();

        assertThat(s.lessons()).extracting(TrainingLessonSummaryResponse::status)
                .containsExactly(LessonStatus.COMPLETED, LessonStatus.COMPLETED, LessonStatus.AVAILABLE);
        assertThat(s.lessons()).extracting(TrainingLessonSummaryResponse::isNew).containsExactly(false, false, true);
    }

    @Test
    void 다_끝낸_뒤_레슨이_2개_더해지면_잠긴_레슨도_새_레슨이다() {
        TrainingSection eq = section(1L, "EARTHQUAKE", "지진 섹션", "지진", 1);
        given(List.of(eq),
                List.of(lesson(10L, eq, 1, T0), lesson(11L, eq, 2, T2), lesson(12L, eq, 3, T3)),
                Set.of(10L),
                List.of(new SectionLastCompletion(1L, T1)));

        TrainingSectionResponse s = service.getSections(1L).getFirst();

        assertThat(s.lessons()).extracting(TrainingLessonSummaryResponse::status)
                .containsExactly(LessonStatus.COMPLETED, LessonStatus.AVAILABLE, LessonStatus.LOCKED);
        assertThat(s.lessons()).extracting(TrainingLessonSummaryResponse::isNew).containsExactly(false, true, true);
    }

    @Test
    void 새_레슨_하나를_끝내면_남은_새_레슨은_이어_하기가_된다() {
        TrainingSection eq = section(1L, "EARTHQUAKE", "지진 섹션", "지진", 1);
        // 레슨 1을 T1에 끝낸 뒤 레슨 2, 3이 T2, T3에 더해졌고, 아이가 레슨 2를 T4에 끝냈다.
        given(List.of(eq),
                List.of(lesson(10L, eq, 1, T0), lesson(11L, eq, 2, T2), lesson(12L, eq, 3, T3)),
                Set.of(10L, 11L),
                List.of(new SectionLastCompletion(1L, T4)));

        TrainingSectionResponse s = service.getSections(1L).getFirst();

        assertThat(s.lessons()).extracting(TrainingLessonSummaryResponse::status)
                .containsExactly(LessonStatus.COMPLETED, LessonStatus.COMPLETED, LessonStatus.AVAILABLE);
        assertThat(s.lessons()).extracting(TrainingLessonSummaryResponse::isNew).containsExactly(false, false, false);
    }

    @Test
    void 하던_중에_더해진_레슨은_그_앞_레슨을_끝낸_뒤에도_새_레슨이_아니다() {
        TrainingSection eq = section(1L, "EARTHQUAKE", "지진 섹션", "지진", 1);
        // 레슨 1을 T1에 끝냈을 때 레슨 2가 남아 있었고, 레슨 3이 T2에 더해진 뒤 레슨 2를 T3에 끝냈다.
        given(List.of(eq),
                List.of(lesson(10L, eq, 1, T0), lesson(11L, eq, 2, T0), lesson(12L, eq, 3, T2)),
                Set.of(10L, 11L),
                List.of(new SectionLastCompletion(1L, T3)));

        TrainingSectionResponse s = service.getSections(1L).getFirst();

        assertThat(s.lessons()).extracting(TrainingLessonSummaryResponse::status)
                .containsExactly(LessonStatus.COMPLETED, LessonStatus.COMPLETED, LessonStatus.AVAILABLE);
        assertThat(s.lessons()).extracting(TrainingLessonSummaryResponse::isNew).containsExactly(false, false, false);
    }

    @Test
    void 다_끝내고_더해진_레슨이_없으면_새_레슨이_없다() {
        TrainingSection eq = section(1L, "EARTHQUAKE", "지진 섹션", "지진", 1);
        given(List.of(eq),
                List.of(lesson(10L, eq, 1, T0), lesson(11L, eq, 2, T0)),
                Set.of(10L, 11L),
                List.of(new SectionLastCompletion(1L, T2)));

        TrainingSectionResponse s = service.getSections(1L).getFirst();

        assertThat(s.lessons()).extracting(TrainingLessonSummaryResponse::isNew).containsExactly(false, false);
    }

    @Test
    void 다른_섹션의_완료_시각은_새_레슨_판단에_쓰지_않는다() {
        TrainingSection eq = section(1L, "EARTHQUAKE", "지진 섹션", "지진", 1);
        TrainingSection water = section(2L, "WATER", "비와 물 섹션", "비와 물", 2);
        // 지진만 T1에 끝냈다. 비와 물 레슨은 그보다 나중(T2)에 생겼지만 아이가 비와 물을 시작한 적이 없다.
        given(List.of(eq, water),
                List.of(lesson(10L, eq, 1, T0), lesson(20L, water, 1, T2)),
                Set.of(10L),
                List.of(new SectionLastCompletion(1L, T1)));

        List<TrainingSectionResponse> result = service.getSections(1L);

        assertThat(result.get(1).lessons()).extracting(TrainingLessonSummaryResponse::isNew).containsExactly(false);
    }

    @Test
    void 레슨을_만든_시각과_마지막_완료_시각이_같으면_새_레슨이_아니다() {
        TrainingSection eq = section(1L, "EARTHQUAKE", "지진 섹션", "지진", 1);

        assertThat(TrainingPathService.isNewLesson(lesson(10L, eq, 1, T1), LessonStatus.AVAILABLE, T1)).isFalse();
        assertThat(TrainingPathService.isNewLesson(lesson(10L, eq, 1, T1), LessonStatus.AVAILABLE, null)).isFalse();
    }

    @Test
    void 끝낸_레슨은_생성_시각이_완료_시각보다_늦게_찍혀도_새_레슨이_아니다() {
        TrainingSection eq = section(1L, "EARTHQUAKE", "지진 섹션", "지진", 1);
        // 서버 시계가 어긋나 레슨 2의 생성 시각(T2)이 마지막 완료 시각(T1)보다 늦게 찍힌 경우
        given(List.of(eq),
                List.of(lesson(10L, eq, 1, T0), lesson(11L, eq, 2, T2)),
                Set.of(10L, 11L),
                List.of(new SectionLastCompletion(1L, T1)));

        TrainingSectionResponse s = service.getSections(1L).getFirst();

        assertThat(s.lessons()).extracting(TrainingLessonSummaryResponse::isNew).containsExactly(false, false);
    }
}
