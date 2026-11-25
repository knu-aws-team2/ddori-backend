package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.verify;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.account.Guardian;
import com.knuawsteam2.backend.account.GuardianRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** 간격을 1초로 줄여 계산한 발화 시각이 이미 지난 상황을 만든다. */
@SpringBootTest(properties = {"guardian.reminder.first-delay=1s", "guardian.reminder.interval=1s"})
@Import(TestcontainersConfiguration.class)
class ReminderScheduleListenerPastFireAtTest {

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

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("DELETE FROM alert_reminder");
        disasterAlertRepository.deleteAll();
        jdbcTemplate.update("DELETE FROM child WHERE name = '지난아이'");
        guardianRepository.findByLoginId("remind-past").ifPresent(guardianRepository::delete);
    }

    @Test
    void 발화_시각이_지났으면_지금부터_1분_뒤로_만든다() {
        Guardian guardian = guardianRepository.save(new Guardian("remind-past", "encoded-password", "김보호"));
        childRepository.save(new Child(guardian, "지난아이", "대구광역시 북구"));
        Instant before = Instant.now();
        DisasterAlert alert = disasterAlertService.receive(new DisasterMessage(
                "SN-SCHED-PAST", "원문", "대구광역시 북구", "긴급재난", "지진", before)).alert();

        ArgumentCaptor<Instant> fireAt = ArgumentCaptor.forClass(Instant.class);
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                verify(timer, atLeast(2)).schedule(any(), anyInt(), any()));
        verify(timer, atLeast(2)).schedule(any(), anyInt(), fireAt.capture());

        List<Instant> values = fireAt.getAllValues();
        assertThat(values).allSatisfy(v -> assertThat(v)
                .isBetween(before.plus(Duration.ofSeconds(55)), Instant.now().plus(Duration.ofSeconds(65))));
        assertThat(alert.getId()).isNotNull();
    }
}
