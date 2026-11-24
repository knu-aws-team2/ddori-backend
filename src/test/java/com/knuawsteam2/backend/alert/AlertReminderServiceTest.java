package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.account.Guardian;
import com.knuawsteam2.backend.account.GuardianRepository;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
@Import(TestcontainersConfiguration.class)
class AlertReminderServiceTest {

    @Autowired
    DisasterAlertService disasterAlertService;

    @Autowired
    AlertReminderRepository alertReminderRepository;

    @Autowired
    GuardianRepository guardianRepository;

    @Autowired
    ChildRepository childRepository;

    @Test
    void 새_알림을_받으면_지역이_맞는_아이만_대상이_된다() {
        Guardian guardian = guardianRepository.save(new Guardian("remind-g1", "encoded-password", "김보호"));
        Child matching = childRepository.save(new Child(guardian, "맞는아이", "대구광역시 북구"));
        childRepository.save(new Child(guardian, "다른지역아이", "서울특별시 강남구"));
        childRepository.save(new Child(guardian, "지역없는아이", null));

        Long alertId = disasterAlertService.receive(message("rem-1")).alert().getId();

        List<AlertReminder> targets = alertReminderRepository.findAllByAlertId(alertId);
        Set<Long> childIds = targets.stream().map(r -> r.getChild().getId()).collect(Collectors.toSet());
        assertThat(childIds).containsExactly(matching.getId());
        assertThat(targets).allSatisfy(target -> {
            assertThat(target.getRemindCount()).isZero();
            assertThat(target.getNoResponseAt()).isNull();
            assertThat(target.getLastRemindedAt()).isNull();
        });
    }

    @Test
    void 다른_보호자의_같은_지역_아이도_대상이다() {
        Guardian first = guardianRepository.save(new Guardian("remind-g2", "encoded-password", "김보호"));
        Guardian second = guardianRepository.save(new Guardian("remind-g3", "encoded-password", "이보호"));
        childRepository.save(new Child(first, "첫째", "대구광역시 북구"));
        childRepository.save(new Child(second, "둘째", "대구광역시 북구"));

        Long alertId = disasterAlertService.receive(message("rem-2")).alert().getId();

        assertThat(alertReminderRepository.findAllByAlertId(alertId)).hasSize(2);
    }

    @Test
    void 같은_일련번호를_다시_받아도_대상이_늘지_않는다() {
        Guardian guardian = guardianRepository.save(new Guardian("remind-g4", "encoded-password", "김보호"));
        childRepository.save(new Child(guardian, "아이", "대구광역시 북구"));

        Long alertId = disasterAlertService.receive(message("rem-3")).alert().getId();
        disasterAlertService.receive(message("rem-3"));

        assertThat(alertReminderRepository.findAllByAlertId(alertId)).hasSize(1);
    }

    @Test
    void 대상_아이가_없으면_줄이_없다() {
        Long alertId = disasterAlertService.receive(message("rem-4")).alert().getId();

        assertThat(alertReminderRepository.existsByAlertId(alertId)).isFalse();
    }

    private DisasterMessage message(String serialNumber) {
        return new DisasterMessage(
                serialNumber,
                "[행정안전부] 대구 북구 지진 발생.",
                "대구광역시 북구",
                "긴급재난",
                "지진",
                Instant.parse("2026-11-20T01:15:00Z"));
    }
}
