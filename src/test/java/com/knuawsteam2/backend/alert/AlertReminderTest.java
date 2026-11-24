package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.account.Child;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class AlertReminderTest {

    private final Instant t0 = Instant.parse("2026-11-25T03:00:00Z");
    private final Instant t1 = t0.plusSeconds(600);
    private final Child child = new Child(null, "하늘", "대구광역시 북구");
    private final DisasterAlert alert = new DisasterAlert(
            new DisasterMessage("1", "메시지", "대구광역시 북구", "긴급재난", "지진", t0));

    @Test
    void 첫_재알림은_횟수와_시각을_채운다() {
        AlertReminder reminder = new AlertReminder(alert, child);

        boolean changed = reminder.remind(1, t0);

        assertThat(changed).isTrue();
        assertThat(reminder.getRemindCount()).isEqualTo((short) 1);
        assertThat(reminder.getNoResponseAt()).isEqualTo(t0);
        assertThat(reminder.getLastRemindedAt()).isEqualTo(t0);
    }

    @Test
    void 다음_재알림은_무응답_시작_시각을_유지한다() {
        AlertReminder reminder = new AlertReminder(alert, child);
        reminder.remind(1, t0);

        boolean changed = reminder.remind(2, t1);

        assertThat(changed).isTrue();
        assertThat(reminder.getRemindCount()).isEqualTo((short) 2);
        assertThat(reminder.getNoResponseAt()).isEqualTo(t0);
        assertThat(reminder.getLastRemindedAt()).isEqualTo(t1);
    }

    @Test
    void 같거나_낮은_회차는_바꾸지_않는다() {
        AlertReminder reminder = new AlertReminder(alert, child);
        reminder.remind(2, t0);

        assertThat(reminder.remind(2, t1)).isFalse();
        assertThat(reminder.remind(1, t1)).isFalse();
        assertThat(reminder.getRemindCount()).isEqualTo((short) 2);
        assertThat(reminder.getLastRemindedAt()).isEqualTo(t0);
    }
}
