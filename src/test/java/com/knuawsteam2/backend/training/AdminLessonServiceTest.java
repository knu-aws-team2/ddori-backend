package com.knuawsteam2.backend.training;

import static com.knuawsteam2.backend.training.AdminLessonFixtures.fourQuestions;
import static com.knuawsteam2.backend.training.AdminLessonFixtures.multipleChoice;
import static com.knuawsteam2.backend.training.AdminLessonFixtures.ox;
import static com.knuawsteam2.backend.training.AdminLessonFixtures.ordering;
import static com.knuawsteam2.backend.training.AdminLessonFixtures.request;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class AdminLessonServiceTest {

    @Autowired
    AdminLessonService service;

    @Autowired
    TrainingSectionRepository sectionRepository;

    @Autowired
    TrainingLessonRepository lessonRepository;

    @Autowired
    TrainingQuestionRepository questionRepository;

    Long earthquakeId() {
        return sectionRepository.findByCode("EARTHQUAKE").orElseThrow().getId();
    }

    @Test
    void 레슨은_섹션의_마지막_단계_다음에_붙고_문제_4개가_순서대로_저장된다() {
        int lastStep = lessonRepository.findMaxStepBySectionId(earthquakeId());

        AdminLessonResponse response = service.create(request(earthquakeId(), fourQuestions()));

        assertThat(response.step()).isEqualTo(lastStep + 1);
        assertThat(response.title()).isEqualTo("엘리베이터에 있을 때");
        assertThat(response.questionCount()).isEqualTo(4);
        List<TrainingQuestion> saved = questionRepository.findAllByLessonIdOrderByQuestionOrderAsc(response.id());
        assertThat(saved).extracting(TrainingQuestion::getQuestionOrder).containsExactly(1, 2, 3, 4);
        assertThat(saved).extracting(TrainingQuestion::getType)
                .containsExactly(QuestionType.OX, QuestionType.OX, QuestionType.MULTIPLE_CHOICE, QuestionType.ORDERING);
    }

    @Test
    void 두_번_저장하면_단계가_하나씩_늘어난다() {
        AdminLessonResponse first = service.create(request(earthquakeId(), fourQuestions()));
        AdminLessonResponse second = service.create(request(earthquakeId(), fourQuestions()));

        assertThat(second.step()).isEqualTo(first.step() + 1);
    }

    @Test
    void 순서_맞추기는_보기를_정답_순서로_저장한다() {
        AdminLessonResponse response = service.create(request(earthquakeId(), fourQuestions()));

        TrainingQuestion orderingQuestion = questionRepository.findAllByLessonIdOrderByQuestionOrderAsc(response.id()).get(3);
        assertThat(orderingQuestion.getOptions()).containsExactly("탁자 아래로", "가스 차단", "출구 확보");
    }

    @Test
    void 검증에_실패한_문제를_모두_알려_주고_아무것도_저장하지_않는다() {
        long lessonsBefore = lessonRepository.count();
        AdminQuestionRequest notInGuide = new AdminQuestionRequest(
                QuestionType.OX, "엘리베이터를 타고 내려가요", List.of("O", "X"), List.of("X"), "계단으로 가요",
                "earthquake.md", "엘리베이터를 타고 빨리 내려갑니다");
        AdminQuestionRequest badFormat = new AdminQuestionRequest(
                QuestionType.OX, "흔들릴 때 탁자 아래로 들어가요", List.of("예", "아니요"), List.of("예"), "몸을 보호해요",
                "earthquake.md", "탁자 아래로 들어가 몸을 보호하고");

        assertThatThrownBy(() -> service.create(request(earthquakeId(), List.of(notInGuide, ox("흔들릴 때 탁자 아래로 들어가요"), badFormat, ordering()))))
                .isInstanceOfSatisfying(InvalidQuestionException.class, e -> assertThat(e.getRejections()).containsExactly(
                        new InvalidQuestionException.Rejection(0, QuestionType.OX, RejectionReason.SOURCE_QUOTE_NOT_FOUND),
                        new InvalidQuestionException.Rejection(2, QuestionType.OX, RejectionReason.INVALID_FORMAT)));
        assertThat(lessonRepository.count()).isEqualTo(lessonsBefore);
    }

    @Test
    void 같은_문제가_두_번_있으면_뒤의_것을_중복으로_거절한다() {
        List<AdminQuestionRequest> questions = List.of(
                ox("흔들릴 때 탁자 아래로 들어가요"), ox("흔들릴 때  탁자 아래로 들어가요"), multipleChoice(), ordering());

        assertThatThrownBy(() -> service.create(request(earthquakeId(), questions)))
                .isInstanceOfSatisfying(InvalidQuestionException.class, e -> assertThat(e.getRejections()).containsExactly(
                        new InvalidQuestionException.Rejection(1, QuestionType.OX, RejectionReason.DUPLICATE)));
    }

    @Test
    void 없는_섹션이면_SectionNotFoundException() {
        assertThatThrownBy(() -> service.create(request(999_999L, fourQuestions())))
                .isInstanceOf(SectionNotFoundException.class);
    }

    @Test
    void 목록은_섹션_순서대로_레슨은_단계_순서대로_주제와_함께_준다() {
        List<AdminSectionResponse> sections = service.getSections();

        assertThat(sections).extracting(AdminSectionResponse::code).containsExactly("EARTHQUAKE", "WATER", "FIRE", "HEAT");
        List<AdminSectionResponse.Lesson> earthquake = sections.getFirst().lessons();
        assertThat(earthquake).extracting(AdminSectionResponse.Lesson::step).isSorted();
        assertThat(earthquake.getFirst().topic()).isEqualTo("지진 발생 시 집 안에서 흔들릴 때 행동요령");
    }

    @Test
    void 저장한_레슨은_목록에서_그_섹션의_마지막에_보인다() {
        AdminLessonResponse created = service.create(request(earthquakeId(), fourQuestions()));

        AdminSectionResponse.Lesson last = service.getSections().getFirst().lessons().getLast();
        assertThat(last.id()).isEqualTo(created.id());
        assertThat(last.step()).isEqualTo(created.step());
        assertThat(last.topic()).isEqualTo("엘리베이터에 있을 때");
    }

    @Test
    void 섹션별_추천_주제를_돌려주고_이미_쓴_주제는_used_true로_표시한다() {
        List<AdminTopicSuggestionResponse> before = service.getTopicSuggestions(earthquakeId());
        assertThat(before).isNotEmpty();
        assertThat(before).filteredOn(s -> s.topic().equals("지진 - 엘리베이터에 있을 경우"))
                .singleElement()
                .satisfies(s -> {
                    assertThat(s.sourceId()).isEqualTo("earthquake.md");
                    assertThat(s.used()).isFalse();
                });

        // 추천 주제 그대로(띄어쓰기 차이 포함) 저장한 경우와 원문 소제목만으로 저장한 경우 모두 used=true
        service.create(new AdminLessonCreateRequest(
                earthquakeId(), "엘리베이터 대피", "지진 -  엘리베이터에있을경우", fourQuestions()));
        service.create(new AdminLessonCreateRequest(
                earthquakeId(), "학교 대피", "학교에 있을 경우", fourQuestions()));

        List<AdminTopicSuggestionResponse> after = service.getTopicSuggestions(earthquakeId());
        assertThat(after).filteredOn(AdminTopicSuggestionResponse::used)
                .extracting(AdminTopicSuggestionResponse::topic)
                .containsExactlyInAnyOrder("지진 - 엘리베이터에 있을 경우", "지진 - 학교에 있을 경우");
    }

    @Test
    void 모든_시드_섹션은_추천_주제를_돌려주고_다른_섹션의_레슨은_used에_영향을_주지_않는다() {
        List<TrainingSection> sections = sectionRepository.findAllByOrderByDisplayOrderAsc();
        assertThat(sections).hasSize(4);
        for (TrainingSection section : sections) {
            assertThat(service.getTopicSuggestions(section.getId())).as(section.getCode()).isNotEmpty();
        }

        Long fireId = sectionRepository.findByCode("FIRE").orElseThrow().getId();
        service.create(new AdminLessonCreateRequest(
                fireId, "엘리베이터 대피", "지진 - 엘리베이터에 있을 경우", fourQuestions()));

        assertThat(service.getTopicSuggestions(earthquakeId()))
                .filteredOn(s -> s.topic().equals("지진 - 엘리베이터에 있을 경우"))
                .singleElement()
                .extracting(AdminTopicSuggestionResponse::used)
                .isEqualTo(false);
    }

    @Test
    void 추천_주제_조회도_없는_섹션이면_SectionNotFoundException() {
        assertThatThrownBy(() -> service.getTopicSuggestions(999_999L))
                .isInstanceOf(SectionNotFoundException.class);
    }
}
