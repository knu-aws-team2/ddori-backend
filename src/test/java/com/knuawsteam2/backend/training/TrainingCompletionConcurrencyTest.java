package com.knuawsteam2.backend.training;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.account.Guardian;
import com.knuawsteam2.backend.account.GuardianRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 여러 스레드가 각자 트랜잭션을 커밋해야 해서 @Transactional을 쓰지 않고, 만든 데이터만 직접 지운다.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class TrainingCompletionConcurrencyTest {

    private static final int THREADS = 5;

    @Autowired
    TrainingCompletionService trainingCompletionService;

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
    JdbcTemplate jdbcTemplate;

    Guardian guardian;
    Child child;

    @AfterEach
    void tearDown() {
        if (child != null) {
            jdbcTemplate.update("DELETE FROM child_badge WHERE child_id = ?", child.getId());
            jdbcTemplate.update("DELETE FROM training_wrong_answer WHERE child_id = ?", child.getId());
            jdbcTemplate.update("DELETE FROM training_lesson_completion WHERE child_id = ?", child.getId());
            childRepository.deleteById(child.getId());
        }
        if (guardian != null) {
            guardianRepository.deleteById(guardian.getId());
        }
    }

    @Test
    void 같은_아이가_동시에_레슨_완료_요청을_보내도_포인트와_배지는_한_번만_지급된다() throws Exception {
        guardian = guardianRepository.save(new Guardian("concurrency03", "encoded-password", "김보호"));
        child = childRepository.save(new Child(guardian, "김아이", "대구광역시 북구"));
        TrainingSection earthquake = sectionRepository.findByCode("EARTHQUAKE").orElseThrow();
        TrainingLesson lesson1 = lessonRepository.findAllBySectionIdOrderByStepAsc(earthquake.getId()).getFirst();
        Long wrongQuestionId = questionRepository.findAllByLessonIdOrderByQuestionOrderAsc(lesson1.getId())
                .getFirst()
                .getId();

        ExecutorService executor = Executors.newFixedThreadPool(THREADS);
        List<CompleteLessonResponse> responses = new ArrayList<>();
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<CompleteLessonResponse>> futures = new ArrayList<>();
            for (int i = 0; i < THREADS; i++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return trainingCompletionService.complete(
                            child.getId(), lesson1.getId(), new CompleteLessonRequest(List.of(wrongQuestionId)));
                }));
            }
            start.countDown();

            for (Future<CompleteLessonResponse> future : futures) {
                responses.add(future.get(10, TimeUnit.SECONDS));
            }
        } finally {
            executor.shutdownNow();
        }

        long firstCompletions = responses.stream().filter(r -> !r.alreadyCompleted()).count();
        long replays = responses.stream().filter(CompleteLessonResponse::alreadyCompleted).count();
        long badgesGranted = responses.stream().filter(r -> r.newBadge() != null).count();

        assertThat(firstCompletions).isEqualTo(1);
        assertThat(replays).isEqualTo(THREADS - 1);
        assertThat(badgesGranted).isEqualTo(1);
        assertThat(responses).filteredOn(r -> !r.alreadyCompleted())
                .singleElement()
                .satisfies(r -> {
                    assertThat(r.pointsEarned()).isEqualTo(10);
                    assertThat(r.newBadge().code()).isEqualTo("FIRST_TRAINING");
                });
        assertThat(responses).filteredOn(CompleteLessonResponse::alreadyCompleted)
                .allSatisfy(r -> {
                    assertThat(r.pointsEarned()).isZero();
                    assertThat(r.newBadge()).isNull();
                });

        assertThat(completionRepository.sumPointsEarnedByChildId(child.getId())).isEqualTo(10);
        Integer completionCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM training_lesson_completion WHERE child_id = ? AND lesson_id = ?",
                Integer.class, child.getId(), lesson1.getId());
        Integer badgeCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM child_badge WHERE child_id = ?",
                Integer.class, child.getId());
        assertThat(completionCount).isEqualTo(1);
        assertThat(badgeCount).isEqualTo(1);

        // 5개 요청이 모두 같은 문제를 틀렸다고 보냈으므로, 누적이 덮어써지지 않았다면 정확히 5다.
        Integer wrongCount = jdbcTemplate.queryForObject(
                "SELECT wrong_count FROM training_wrong_answer WHERE child_id = ? AND question_id = ?",
                Integer.class, child.getId(), wrongQuestionId);
        assertThat(wrongCount).isEqualTo(THREADS);
    }
}
