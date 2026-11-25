package com.knuawsteam2.backend.training;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;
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
}
