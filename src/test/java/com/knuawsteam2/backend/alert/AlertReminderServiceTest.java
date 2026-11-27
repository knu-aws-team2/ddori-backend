package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.account.Child;
import com.knuawsteam2.backend.account.ChildRepository;
import com.knuawsteam2.backend.account.Guardian;
import com.knuawsteam2.backend.account.GuardianRepository;
import jakarta.persistence.EntityManager;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
@Import(TestcontainersConfiguration.class)
@RecordApplicationEvents
class AlertReminderServiceTest {

    @Autowired
    DisasterAlertService disasterAlertService;

    @Autowired
    AlertReminderRepository alertReminderRepository;

    @Autowired
    GuardianRepository guardianRepository;

    @Autowired
    ChildRepository childRepository;

    @Autowired
    AlertReplyRepository alertReplyRepository;

    @Autowired
    AlertReminderService alertReminderService;

    @Autowired
    EntityManager entityManager;

    @Autowired
    ApplicationEvents events;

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

    @Test
    void 알림_발송_시각보다_늦게_등록된_아이는_재알림_대상에서_빠진다() {
        Guardian guardian = guardianRepository.save(new Guardian("remind-g5", "encoded-password", "김보호"));
        Instant issuedAt = Instant.now().minus(Duration.ofMinutes(10)).truncatedTo(ChronoUnit.MICROS);
        Child registeredBefore = registeredChild(guardian, "먼저등록", "대구광역시 북구", issuedAt.minus(Duration.ofMinutes(20)));
        Child registeredAtSame = registeredChild(guardian, "동시등록", "대구광역시 북구", issuedAt);
        registeredChild(guardian, "나중등록", "대구광역시 북구", issuedAt.plus(Duration.ofMinutes(5)));

        Long alertId = disasterAlertService.receive(message("rem-late", issuedAt)).alert().getId();

        Set<Long> childIds = alertReminderRepository.findAllByAlertId(alertId).stream()
                .map(r -> r.getChild().getId())
                .collect(Collectors.toSet());
        assertThat(childIds).containsExactlyInAnyOrder(registeredBefore.getId(), registeredAtSame.getId());
    }

    @Test
    void 기존_대상_행이_있어도_등록_전_알림은_재알림하지_않는다() {
        Guardian guardian = guardianRepository.save(new Guardian("remind-legacy", "encoded-password", "김보호"));
        Child late = childRepository.save(new Child(guardian, "나중등록", "대구광역시 북구"));
        Instant issuedAt = late.getCreatedAt().minusSeconds(60);
        DisasterAlert alert = disasterAlertService.receive(message("rem-legacy", issuedAt)).alert();
        AlertReminder legacy = alertReminderRepository.save(new AlertReminder(alert, late));

        assertThat(alertReminderService.fire(alert.getId(), 1, Instant.now())).isZero();
        assertThat(legacy.getRemindCount()).isZero();
        assertThat(reminded()).isEmpty();
    }

    private Child registeredChild(Guardian guardian, String name, String region, Instant createdAt) {
        Child saved = childRepository.save(
                new Child(guardianRepository.getReferenceById(guardian.getId()), name, region));
        entityManager.flush();
        entityManager.createNativeQuery("UPDATE child SET created_at = :createdAt WHERE id = :id")
                .setParameter("createdAt", createdAt)
                .setParameter("id", saved.getId())
                .executeUpdate();
        entityManager.clear();
        return childRepository.findById(saved.getId()).orElseThrow();
    }

    private static final Instant T1 = Instant.parse("2026-11-25T03:10:00Z");
    private static final Instant T2 = T1.plus(10, ChronoUnit.MINUTES);

    private record Scenario(DisasterAlert alert, Guardian guardian, Child safe, Child help, Child silent) {}

    private Scenario scenario(String serial, String loginId) {
        Guardian guardian = guardianRepository.save(new Guardian(loginId, "encoded-password", "김보호"));
        Child safe = childRepository.save(new Child(guardian, "안전", "대구광역시 북구"));
        Child help = childRepository.save(new Child(guardian, "도움", "대구광역시 북구"));
        Child silent = childRepository.save(new Child(guardian, "무응답", "대구광역시 북구"));
        DisasterAlert alert = disasterAlertService.receive(message(serial)).alert();
        alertReplyRepository.save(new AlertReply(safe, alert, ReplyStatus.SAFE, null, T1));
        alertReplyRepository.save(new AlertReply(help, alert, ReplyStatus.HELP, null, T1));
        return new Scenario(alert, guardian, safe, help, silent);
    }

    private AlertReminder reminderOf(Scenario s, Child child) {
        return alertReminderRepository.findAllByAlertId(s.alert().getId()).stream()
                .filter(r -> r.getChild().getId().equals(child.getId()))
                .findFirst().orElseThrow();
    }

    private List<AlertRemindedEvent> reminded() {
        return events.stream(AlertRemindedEvent.class).toList();
    }

    @Test
    void 첫_회차에는_응답하지_않은_아이만_응답_없음이_된다() {
        Scenario s = scenario("rem-f1", "remind-f1");

        int updated = alertReminderService.fire(s.alert().getId(), 1, T1);

        assertThat(updated).isEqualTo(1);
        AlertReminder silent = reminderOf(s, s.silent());
        assertThat(silent.getRemindCount()).isEqualTo((short) 1);
        assertThat(silent.getNoResponseAt()).isEqualTo(T1);
        assertThat(silent.getLastRemindedAt()).isEqualTo(T1);
        for (Child replied : List.of(s.safe(), s.help())) {
            AlertReminder untouched = reminderOf(s, replied);
            assertThat(untouched.getRemindCount()).isZero();
            assertThat(untouched.getNoResponseAt()).isNull();
            assertThat(untouched.getLastRemindedAt()).isNull();
        }
        assertThat(reminded()).singleElement().satisfies(event -> {
            assertThat(event.alertId()).isEqualTo(s.alert().getId());
            assertThat(event.childId()).isEqualTo(s.silent().getId());
            assertThat(event.guardianId()).isEqualTo(s.guardian().getId());
            assertThat(event.remindCount()).isEqualTo(1);
            assertThat(event.maxRemindCount()).isEqualTo(2);
            assertThat(event.remindedAt()).isEqualTo(T1);
            assertThat(event.last()).isFalse();
        });
    }

    @Test
    void 두_번째_회차는_noResponseAt_을_유지하고_last_가_true다() {
        Scenario s = scenario("rem-f2", "remind-f2");

        alertReminderService.fire(s.alert().getId(), 1, T1);
        int updated = alertReminderService.fire(s.alert().getId(), 2, T2);

        assertThat(updated).isEqualTo(1);
        AlertReminder silent = reminderOf(s, s.silent());
        assertThat(silent.getRemindCount()).isEqualTo((short) 2);
        assertThat(silent.getNoResponseAt()).isEqualTo(T1);
        assertThat(silent.getLastRemindedAt()).isEqualTo(T2);
        assertThat(reminded()).hasSize(2);
        assertThat(reminded().get(1).last()).isTrue();
        assertThat(reminded().get(1).remindCount()).isEqualTo(2);
    }

    @Test
    void 같은_회차를_두_번_받아도_한_번만_처리한다() {
        Scenario s = scenario("rem-f3", "remind-f3");

        alertReminderService.fire(s.alert().getId(), 1, T1);
        int again = alertReminderService.fire(s.alert().getId(), 1, T2);

        assertThat(again).isZero();
        assertThat(reminded()).hasSize(1);
        assertThat(reminderOf(s, s.silent()).getLastRemindedAt()).isEqualTo(T1);
    }

    @Test
    void 낮은_회차가_늦게_와도_무시한다() {
        Scenario s = scenario("rem-f4", "remind-f4");

        alertReminderService.fire(s.alert().getId(), 2, T2);
        int late = alertReminderService.fire(s.alert().getId(), 1, T1);

        assertThat(late).isZero();
        assertThat(reminderOf(s, s.silent()).getRemindCount()).isEqualTo((short) 2);
        assertThat(reminded()).hasSize(1);
    }

    @Test
    void 범위_밖_회차와_없는_알림은_무시한다() {
        Scenario s = scenario("rem-f5", "remind-f5");

        assertThat(alertReminderService.fire(s.alert().getId(), 0, T1)).isZero();
        assertThat(alertReminderService.fire(s.alert().getId(), 3, T1)).isZero();
        assertThat(alertReminderService.fire(999999L, 1, T1)).isZero();
        assertThat(reminded()).isEmpty();
    }

    private DisasterMessage message(String serialNumber) {
        return message(serialNumber, Instant.now());
    }

    private DisasterMessage message(String serialNumber, Instant issuedAt) {
        return new DisasterMessage(
                serialNumber,
                "[행정안전부] 대구 북구 지진 발생.",
                "대구광역시 북구",
                "긴급재난",
                "지진",
                issuedAt);
    }
}
