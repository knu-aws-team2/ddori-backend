package com.knuawsteam2.backend.training;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.TestcontainersConfiguration;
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
class AdminLessonConcurrencyTest {

    private static final int THREADS = 5;

    @Autowired
    AdminLessonService service;

    @Autowired
    TrainingSectionRepository sectionRepository;

    @Autowired
    TrainingLessonRepository lessonRepository;

    @Autowired
    JdbcTemplate jdbcTemplate;

    Long sectionId;
    Integer stepBefore;

    // 일부 요청이 실패해도 이미 커밋된 레슨이 남지 않게, 테스트 전 마지막 단계보다 큰 레슨을 모두 지운다.
    @AfterEach
    void tearDown() {
        if (sectionId == null || stepBefore == null) {
            return;
        }
        jdbcTemplate.update(
                "DELETE FROM training_question WHERE lesson_id IN "
                        + "(SELECT id FROM training_lesson WHERE section_id = ? AND step > ?)",
                sectionId, stepBefore);
        jdbcTemplate.update("DELETE FROM training_lesson WHERE section_id = ? AND step > ?", sectionId, stepBefore);
    }

    @Test
    void 같은_섹션에_동시에_저장해도_단계가_겹치지_않는다() throws Exception {
        sectionId = sectionRepository.findByCode("FIRE").orElseThrow().getId();
        stepBefore = lessonRepository.findMaxStepBySectionId(sectionId);
        AdminLessonCreateRequest request = AdminLessonFixtures.request(sectionId, AdminLessonFixtures.fourQuestions());

        ExecutorService executor = Executors.newFixedThreadPool(THREADS);
        List<AdminLessonResponse> responses = new ArrayList<>();
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<AdminLessonResponse>> futures = new ArrayList<>();
            for (int i = 0; i < THREADS; i++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return service.create(request);
                }));
            }
            start.countDown();
            for (Future<AdminLessonResponse> future : futures) {
                responses.add(future.get(10, TimeUnit.SECONDS));
            }
        } finally {
            executor.shutdownNow();
        }

        List<Integer> steps = responses.stream().map(AdminLessonResponse::step).sorted().toList();
        assertThat(steps).containsExactly(stepBefore + 1, stepBefore + 2, stepBefore + 3, stepBefore + 4, stepBefore + 5);
    }
}
