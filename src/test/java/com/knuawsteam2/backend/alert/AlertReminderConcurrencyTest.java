package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.account.Guardian;
import com.knuawsteam2.backend.account.GuardianRepository;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;

/** 스레드마다 트랜잭션을 커밋해야 해서 @Transactional 을 쓰지 않고, 만든 데이터를 직접 지운다. */
@SpringBootTest
@Import({TestcontainersConfiguration.class, AlertReminderConcurrencyTest.CollectorConfig.class})
class AlertReminderConcurrencyTest {

    static class Collector {
        final List<AlertRemindedEvent> events = new CopyOnWriteArrayList<>();

        @EventListener
        void on(AlertRemindedEvent event) {
            events.add(event);
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class CollectorConfig {
        @Bean
        Collector collector() {
            return new Collector();
        }
    }

    @Autowired
    AlertReminderService service;

    @Autowired
    AlertReminderRepository alertReminderRepository;

    @Autowired
    DisasterAlertRepository disasterAlertRepository;

    @Autowired
    GuardianRepository guardianRepository;

    @Autowired
    ChildRepository childRepository;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    Collector collector;

    Guardian guardian;
    DisasterAlert alert;
    Child child;

    @BeforeEach
    void setUp() {
        guardian = guardianRepository.save(new Guardian("remind-conc", "encoded-password", "김보호"));
        child = childRepository.save(new Child(guardian, "무응답", "대구광역시 북구"));
        alert = disasterAlertRepository.save(new DisasterAlert(new DisasterMessage(
                "SN-REMIND-CONC", "원문", "대구광역시 북구", "긴급재난", "지진", Instant.now())));
        alertReminderRepository.save(new AlertReminder(alert, child));
        collector.events.clear();
    }

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("DELETE FROM alert_reminder WHERE alert_id = ?", alert.getId());
        disasterAlertRepository.deleteById(alert.getId());
        childRepository.deleteById(child.getId());
        guardianRepository.deleteById(guardian.getId());
    }

    private void runConcurrently(int... rounds) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(rounds.length);
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<Integer>> futures = new java.util.ArrayList<>();
            for (int round : rounds) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return service.fire(alert.getId(), round, Instant.now());
                }));
            }
            start.countDown();
            for (Future<Integer> future : futures) {
                future.get(20, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void 같은_회차를_동시에_받아도_이벤트는_한_번만_나간다() throws Exception {
        runConcurrently(1, 1, 1, 1);

        assertThat(collector.events).hasSize(1);
        assertThat(alertReminderRepository.findAllByAlertId(alert.getId()))
                .singleElement().satisfies(r -> assertThat(r.getRemindCount()).isEqualTo((short) 1));
    }

    @Test
    void 두_회차가_동시에_와도_횟수는_뒤_회차로_남는다() throws Exception {
        runConcurrently(2, 1);

        assertThat(alertReminderRepository.findAllByAlertId(alert.getId()))
                .singleElement().satisfies(r -> assertThat(r.getRemindCount()).isEqualTo((short) 2));
    }
}
