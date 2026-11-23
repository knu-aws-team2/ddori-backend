package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.account.Guardian;
import com.knuawsteam2.backend.account.GuardianRepository;
import java.time.Instant;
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
 * 여러 스레드가 각자 트랜잭션을 커밋해야 해서 @Transactional(테스트 후 롤백)을 쓰지 않는다.
 * 대신 만든 데이터를 직접 지운다.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AlertReplyConcurrencyTest {

    private static final int THREADS = 5;

    @Autowired
    AlertReplyService alertReplyService;

    @Autowired
    AlertReplyRepository alertReplyRepository;

    @Autowired
    ChildRepository childRepository;

    @Autowired
    GuardianRepository guardianRepository;

    @Autowired
    DisasterAlertRepository disasterAlertRepository;

    @Autowired
    JdbcTemplate jdbcTemplate;

    Guardian guardian;
    Child child;
    DisasterAlert alert;

    @AfterEach
    void tearDown() {
        // 준비 중에 실패했으면 만들어진 것만 지운다.
        if (child != null) {
            jdbcTemplate.update("DELETE FROM alert_reply WHERE child_id = ?", child.getId());
            childRepository.deleteById(child.getId());
        }
        if (guardian != null) {
            guardianRepository.deleteById(guardian.getId());
        }
        if (alert != null) {
            disasterAlertRepository.deleteById(alert.getId());
        }
    }

    @Test
    void 같은_아이가_동시에_응답해도_예외_없이_한_줄만_남는다() throws Exception {
        guardian = guardianRepository.save(new Guardian("concurrency02", "encoded-password", "김보호"));
        child = childRepository.save(new Child(guardian, "김아이", "대구광역시 북구"));
        alert = disasterAlertRepository.save(new DisasterAlert(new DisasterMessage(
                "SN-CONCURRENCY-REPLY", "원문", "대구광역시 북구", "긴급재난", "지진", Instant.now())));

        ExecutorService executor = Executors.newFixedThreadPool(THREADS);
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<Void>> results = new ArrayList<>();
            for (int i = 0; i < THREADS; i++) {
                ReplyStatus status = i % 2 == 0 ? ReplyStatus.SAFE : ReplyStatus.HELP;
                results.add(executor.submit(() -> {
                    start.await();
                    alertReplyService.reply(child.getId(), alert.getId(), new AlertReplyRequest(status, null));
                    return null;
                }));
            }
            start.countDown();

            for (Future<Void> result : results) {
                result.get(10, TimeUnit.SECONDS);  // 예외가 있으면 여기서 터진다.
            }
        } finally {
            executor.shutdownNow();
        }

        assertThat(alertReplyRepository.findByChildIdAndAlertId(child.getId(), alert.getId())).isPresent();
        Integer count = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM alert_reply WHERE child_id = ? AND alert_id = ?",
                Integer.class, child.getId(), alert.getId());
        assertThat(count).isEqualTo(1);
    }
}
