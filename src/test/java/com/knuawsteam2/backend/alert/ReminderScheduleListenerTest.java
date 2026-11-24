package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.account.Guardian;
import com.knuawsteam2.backend.account.GuardianRepository;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** 커밋 뒤 다른 스레드에서 도는 리스너를 보므로 @Transactional 을 쓰지 않고, 만든 데이터를 직접 지운다. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ReminderScheduleListenerTest {

    @Autowired
    DisasterAlertService disasterAlertService;

    @Autowired
    DisasterAlertRepository disasterAlertRepository;

    @Autowired
    GuardianRepository guardianRepository;

    @Autowired
    ChildRepository childRepository;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @MockitoBean
    ReminderTimer timer;

    Guardian guardian;
    Child child;

    @BeforeEach
    void setUp() {
        guardian = guardianRepository.save(new Guardian("remind-sched", "encoded-password", "김보호"));
        child = childRepository.save(new Child(guardian, "대상아이", "대구광역시 북구"));
    }

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("DELETE FROM alert_reminder");
        disasterAlertRepository.deleteAll();
        childRepository.deleteById(child.getId());
        guardianRepository.deleteById(guardian.getId());
    }

    private DisasterMessage message(String serial, String region) {
        return new DisasterMessage(serial, "원문", region, "긴급재난", "지진", Instant.now());
    }

    @Test
    void 새_알림이_커밋되면_회차마다_일정을_만든다() {
        DisasterAlert alert = disasterAlertService.receive(message("SN-SCHED-1", "대구광역시 북구")).alert();
        Instant createdAt = disasterAlertRepository.findById(alert.getId()).orElseThrow().getCreatedAt();

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            verify(timer).schedule(alert.getId(), 1, createdAt.plus(Duration.ofMinutes(10)));
            verify(timer).schedule(alert.getId(), 2, createdAt.plus(Duration.ofMinutes(20)));
        });
        verify(timer, times(2)).schedule(any(), org.mockito.ArgumentMatchers.anyInt(), any());
    }

    @Test
    void 대상이_없으면_일정을_만들지_않는다() throws Exception {
        disasterAlertService.receive(message("SN-SCHED-2", "제주특별자치도 제주시"));

        Thread.sleep(500);
        verify(timer, never()).schedule(any(), org.mockito.ArgumentMatchers.anyInt(), any());
    }

    @Test
    void 같은_일련번호를_다시_받으면_일정을_다시_만들지_않는다() {
        DisasterAlert alert = disasterAlertService.receive(message("SN-SCHED-3", "대구광역시 북구")).alert();
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                verify(timer, times(2)).schedule(eq(alert.getId()), org.mockito.ArgumentMatchers.anyInt(), any()));

        disasterAlertService.receive(message("SN-SCHED-3", "대구광역시 북구"));

        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        verify(timer, times(2)).schedule(any(), org.mockito.ArgumentMatchers.anyInt(), any());
    }

    @Test
    void 일정_만들기가_실패해도_알림과_대상은_저장되어_있다() {
        doThrow(new RuntimeException("스케줄러 장애")).when(timer).schedule(any(), org.mockito.ArgumentMatchers.anyInt(), any());

        DisasterAlert alert = disasterAlertService.receive(message("SN-SCHED-4", "대구광역시 북구")).alert();

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                verify(timer, times(2)).schedule(eq(alert.getId()), org.mockito.ArgumentMatchers.anyInt(), any()));
        assertThat(disasterAlertRepository.findById(alert.getId())).isPresent();
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM alert_reminder WHERE alert_id = ?", Integer.class, alert.getId());
        assertThat(rows).isEqualTo(1);
    }
}
