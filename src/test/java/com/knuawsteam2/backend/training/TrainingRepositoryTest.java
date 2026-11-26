package com.knuawsteam2.backend.training;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.account.Guardian;
import com.knuawsteam2.backend.account.GuardianRepository;
import com.knuawsteam2.backend.global.config.JpaAuditingConfig;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 훈련 테이블(V10)과 초기 시드 데이터(V11)가 Flyway와 ddl-auto: validate를 통과하고
 * 스키마 제약 조건과 조회 메서드가 의도대로 동작하는지 검증한다.
 */
@DataJpaTest
@Import({TestcontainersConfiguration.class, JpaAuditingConfig.class})
class TrainingRepositoryTest {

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
    BadgeRepository badgeRepository;

    @Autowired
    ChildBadgeRepository childBadgeRepository;

    @Autowired
    GuardianRepository guardianRepository;

    @Autowired
    ChildRepository childRepository;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Test
    void 섹션_4개가_표시_순서대로_들어_있다() {
        List<TrainingSection> sections = sectionRepository.findAllByOrderByDisplayOrderAsc();

        assertThat(sections).extracting(TrainingSection::getCode)
                .containsExactly("EARTHQUAKE", "WATER", "FIRE", "HEAT");
        assertThat(sections).extracting(TrainingSection::getDisasterGroup)
                .containsExactly("지진", "비와 물", "불", "더위");
        assertThat(sections).allSatisfy(section -> {
            assertThat(section.getTitle()).doesNotContain("·", "—");
            assertThat(section.getDisasterGroup()).doesNotContain("·", "—");
        });
    }

    @Test
    void 초기_시드_레슨마다_검수된_문제가_4개씩_순서대로_들어_있다() {
        List<TrainingLesson> lessons = lessonRepository.findAllByOrderBySectionIdAscStepAsc();

        assertThat(lessons).hasSize(5);
        assertThat(lessons).allSatisfy(lesson -> {
            assertThat(lesson.getTitle()).isNotBlank().doesNotContain("·", "—");
            assertThat(lesson.getTopic()).isNotBlank();

            List<TrainingQuestion> questions = questionRepository
                    .findAllByLessonIdOrderByQuestionOrderAsc(lesson.getId());
            assertThat(questions).hasSize(4);
            assertThat(questions).extracting(TrainingQuestion::getQuestionOrder)
                    .containsExactly(1, 2, 3, 4);
            assertThat(questions).allSatisfy(q -> {
                assertThat(q.getType()).isNotNull();
                assertThat(q.getQuestion()).isNotBlank().doesNotContain("·", "—");
                assertThat(q.getOptions()).hasSizeGreaterThanOrEqualTo(2)
                        .allSatisfy(option -> assertThat(option).doesNotContain("·", "—"));
                assertThat(q.getAnswer()).isNotEmpty()
                        .allSatisfy(ans -> assertThat(ans).doesNotContain("·", "—"));
                assertThat(q.getExplanation()).isNotBlank().doesNotContain("·", "—");
                assertThat(q.getSourceId()).endsWith(".md");
                assertThat(q.getSourceQuote()).isNotBlank();
            });
        });
    }

    @Test
    void 한_섹션에_같은_step의_레슨을_중복_저장할_수_없다() {
        TrainingSection earthquake = sectionRepository.findByCode("EARTHQUAKE").orElseThrow();

        assertThatThrownBy(() -> {
            lessonRepository.saveAndFlush(new TrainingLesson(earthquake, 1, "중복 레슨", "중복 주제"));
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 레슨에_5번_문제를_넣으면_CHECK_제약으로_거부된다() {
        Long lessonId = lessonRepository.findAllByOrderBySectionIdAscStepAsc().getFirst().getId();

        assertThatThrownBy(() -> jdbcTemplate.update(
                """
                INSERT INTO training_question
                    (lesson_id, question_order, type, question, options, answer, explanation, source_id, source_quote, created_at, updated_at)
                VALUES (?, 5, 'OX', '문제', '["O","X"]'::jsonb, '["O"]'::jsonb, '해설', 'earthquake.md', '근거', NOW(), NOW())
                """,
                lessonId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 정답이_보기에_없으면_CHECK_제약으로_거부된다() {
        Long lessonId = lessonRepository.findAllByOrderBySectionIdAscStepAsc().getFirst().getId();
        jdbcTemplate.update("DELETE FROM training_question WHERE lesson_id = ? AND question_order = 4", lessonId);

        assertThatThrownBy(() -> jdbcTemplate.update(
                """
                INSERT INTO training_question
                    (lesson_id, question_order, type, question, options, answer, explanation, source_id, source_quote, created_at, updated_at)
                VALUES (?, 4, 'MULTIPLE_CHOICE', '문제', '["책상", "창문"]'::jsonb, '["책상 "]'::jsonb, '해설', 'earthquake.md', '근거', NOW(), NOW())
                """,
                lessonId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 순서_맞추기_정답이_보기_전체가_아니면_CHECK_제약으로_거부된다() {
        Long lessonId = lessonRepository.findAllByOrderBySectionIdAscStepAsc().getFirst().getId();
        jdbcTemplate.update("DELETE FROM training_question WHERE lesson_id = ? AND question_order = 4", lessonId);

        assertThatThrownBy(() -> jdbcTemplate.update(
                """
                INSERT INTO training_question
                    (lesson_id, question_order, type, question, options, answer, explanation, source_id, source_quote, created_at, updated_at)
                VALUES (?, 4, 'ORDERING', '문제', '["가", "나", "다"]'::jsonb, '["가", "나"]'::jsonb, '해설', 'earthquake.md', '근거', NOW(), NOW())
                """,
                lessonId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 시드_객관식_정답이_첫_번째_보기에만_몰려_있지_않다() {
        List<Integer> answerPositions = lessonRepository.findAllByOrderBySectionIdAscStepAsc().stream()
                .flatMap(lesson -> questionRepository.findAllByLessonIdOrderByQuestionOrderAsc(lesson.getId()).stream())
                .filter(q -> q.getType() == QuestionType.MULTIPLE_CHOICE)
                .map(q -> q.getOptions().indexOf(q.getAnswer().getFirst()))
                .toList();

        assertThat(answerPositions).isNotEmpty().doesNotContain(-1);
        assertThat(answerPositions.stream().distinct().count()).isGreaterThan(1);
    }

    @Test
    void 같은_아이가_같은_레슨을_중복_완료_저장할_수_없다() {
        Guardian guardian = guardianRepository.save(new Guardian("trainparent1", "encoded-pw", "김보호"));
        Child child = childRepository.save(new Child(guardian, "김아이", "대구광역시 북구"));
        TrainingLesson lesson = lessonRepository.findAllByOrderBySectionIdAscStepAsc().getFirst();

        completionRepository.saveAndFlush(new TrainingLessonCompletion(child, lesson, 15, Instant.now()));

        assertThatThrownBy(() -> completionRepository
                .saveAndFlush(new TrainingLessonCompletion(child, lesson, 10, Instant.now())))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 포인트를_빠뜨린_완료_기록은_기본값_없이_거부된다() {
        Guardian guardian = guardianRepository.save(new Guardian("trainparent5", "encoded-pw", "김보호"));
        Child child = childRepository.save(new Child(guardian, "김아이", "대구광역시 북구"));
        TrainingLesson lesson = lessonRepository.findAllByOrderBySectionIdAscStepAsc().getFirst();

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO training_lesson_completion (child_id, lesson_id, completed_at) VALUES (?, ?, NOW())",
                child.getId(), lesson.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 아이별_완료한_레슨_id_집합과_누적_포인트를_조회한다() {
        Guardian guardian = guardianRepository.save(new Guardian("trainparent2", "encoded-pw", "김보호"));
        Child child1 = childRepository.save(new Child(guardian, "김아이", "대구광역시 북구"));
        Child child2 = childRepository.save(new Child(guardian, "이아이", "대구광역시 북구"));
        List<TrainingLesson> lessons = lessonRepository.findAllByOrderBySectionIdAscStepAsc();

        completionRepository.saveAndFlush(new TrainingLessonCompletion(child1, lessons.get(0), 15, Instant.now()));
        completionRepository.saveAndFlush(new TrainingLessonCompletion(child1, lessons.get(1), 10, Instant.now()));
        completionRepository.saveAndFlush(new TrainingLessonCompletion(child2, lessons.get(2), 8, Instant.now()));

        Set<Long> child1Completed = completionRepository.findCompletedLessonIdsByChildId(child1.getId());
        Set<Long> child2Completed = completionRepository.findCompletedLessonIdsByChildId(child2.getId());

        assertThat(child1Completed).containsExactlyInAnyOrder(lessons.get(0).getId(), lessons.get(1).getId());
        assertThat(child2Completed).containsExactly(lessons.get(2).getId());
        assertThat(completionRepository.sumPointsEarnedByChildId(child1.getId())).isEqualTo(25);
        assertThat(completionRepository.sumPointsEarnedByChildId(child2.getId())).isEqualTo(8);
        assertThat(completionRepository.sumPointsEarnedByChildId(999_999L)).isZero();
    }

    @Test
    void 섹션마다_아이가_마지막으로_끝낸_시각을_조회한다() {
        Guardian guardian = guardianRepository.save(new Guardian("trainparent6", "encoded-pw", "김보호"));
        Child child = childRepository.save(new Child(guardian, "김아이", "대구광역시 북구"));
        Child other = childRepository.save(new Child(guardian, "이아이", "대구광역시 북구"));
        // 시드 레슨 순서: 지진 1, 지진 2, 비와 물 1, 불 1, 더위 1
        List<TrainingLesson> lessons = lessonRepository.findAllByOrderBySectionIdAscStepAsc();
        TrainingLesson earthquake1 = lessons.get(0);
        TrainingLesson earthquake2 = lessons.get(1);
        TrainingLesson water1 = lessons.get(2);
        TrainingLesson fire1 = lessons.get(3);
        Instant t1 = Instant.parse("2026-11-20T09:00:00Z");
        Instant t2 = Instant.parse("2026-11-21T09:00:00Z");
        Instant t3 = Instant.parse("2026-11-22T09:00:00Z");

        completionRepository.saveAndFlush(new TrainingLessonCompletion(child, earthquake1, 10, t1));
        completionRepository.saveAndFlush(new TrainingLessonCompletion(child, earthquake2, 10, t3));
        completionRepository.saveAndFlush(new TrainingLessonCompletion(child, water1, 10, t2));
        completionRepository.saveAndFlush(new TrainingLessonCompletion(other, fire1, 10, t3));

        assertThat(completionRepository.findLastCompletionsByChildId(child.getId()))
                .containsExactlyInAnyOrder(
                        new SectionLastCompletion(earthquake1.getSection().getId(), t3),
                        new SectionLastCompletion(water1.getSection().getId(), t2));
        assertThat(completionRepository.findLastCompletionsByChildId(999_999L)).isEmpty();
    }

    @Test
    void 훈련_배지_5종이_시드_데이터로_들어_있다() {
        List<Badge> badges = badgeRepository.findAllByOrderByIdAsc();

        assertThat(badges).extracting(Badge::getCode)
                .containsExactly(
                        "FIRST_TRAINING",
                        "EARTHQUAKE_MASTER",
                        "WATER_MASTER",
                        "FIRE_MASTER",
                        "HEAT_MASTER");
        assertThat(badges).extracting(Badge::getName)
                .containsExactly("준비 새싹", "튼튼 거북이", "우산 지킴이", "불조심 소방관", "더위 지킴이");
        assertThat(badges).extracting(Badge::getRequiredLessonCount)
                .containsExactly(1, 3, 3, 3, 3);
        assertThat(badges.getFirst().getSection()).isNull();
        assertThat(badges.subList(1, badges.size()))
                .allSatisfy(badge -> assertThat(badge.getSection()).isNotNull());
        assertThat(badges).allSatisfy(badge -> assertThat(badge.getName()).doesNotContain("·", "—"));
    }

    @Test
    void 같은_아이는_같은_문제_오답을_중복_저장할_수_없다() {
        Guardian guardian = guardianRepository.save(new Guardian("trainparent3", "encoded-pw", "김보호"));
        Child child = childRepository.save(new Child(guardian, "박아이", "대구광역시 북구"));
        TrainingLesson lesson = lessonRepository.findAllByOrderBySectionIdAscStepAsc().getFirst();
        TrainingQuestion question = questionRepository.findAllByLessonIdOrderByQuestionOrderAsc(lesson.getId()).getFirst();

        wrongAnswerRepository.saveAndFlush(new TrainingWrongAnswer(child, question, Instant.now()));
        assertThatThrownBy(() -> wrongAnswerRepository
                .saveAndFlush(new TrainingWrongAnswer(child, question, Instant.now())))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 같은_아이는_같은_배지를_중복_저장할_수_없다() {
        Guardian guardian = guardianRepository.save(new Guardian("trainparent4", "encoded-pw", "김보호"));
        Child child = childRepository.save(new Child(guardian, "최아이", "대구광역시 북구"));
        Badge firstBadge = badgeRepository.findByCode("FIRST_TRAINING").orElseThrow();

        childBadgeRepository.saveAndFlush(new ChildBadge(child, firstBadge, Instant.now()));
        assertThatThrownBy(() -> childBadgeRepository
                .saveAndFlush(new ChildBadge(child, firstBadge, Instant.now())))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
