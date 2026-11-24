package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class ReminderPropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(ReminderConfig.class);

    @Test
    void 아무것도_정하지_않으면_기본값이_쓰인다() {
        runner.run(context -> {
            ReminderProperties properties = context.getBean(ReminderProperties.class);
            assertThat(properties.timer()).isEqualTo("local");
            assertThat(properties.firstDelay()).isEqualTo(Duration.ofMinutes(10));
            assertThat(properties.interval()).isEqualTo(Duration.ofMinutes(10));
            assertThat(properties.maxCount()).isEqualTo(2);
            assertThat(properties.waitTime()).isEqualTo(Duration.ofSeconds(20));
            assertThat(properties.maxMessages()).isEqualTo(10);
        });
    }

    @Test
    void 회차마다_간격만큼_뒤에_실행한다() {
        ReminderProperties properties = new ReminderProperties(null, null, null, null, null, null, null, null, null, null);
        Instant base = Instant.parse("2026-11-25T03:00:00Z");

        assertThat(properties.fireAt(base, 1)).isEqualTo(base.plus(Duration.ofMinutes(10)));
        assertThat(properties.fireAt(base, 2)).isEqualTo(base.plus(Duration.ofMinutes(20)));
    }

    @Test
    void 프로퍼티로_횟수를_바꿀_수_있다() {
        runner.withPropertyValues("guardian.reminder.max-count=3", "guardian.reminder.first-delay=1m")
                .run(context -> {
                    ReminderProperties properties = context.getBean(ReminderProperties.class);
                    assertThat(properties.maxCount()).isEqualTo(3);
                    assertThat(properties.firstDelay()).isEqualTo(Duration.ofMinutes(1));
                });
    }

    @Test
    void 횟수가_1보다_작으면_시작할_때_실패한다() {
        assertThatThrownBy(() -> new ReminderProperties("local", Duration.ofMinutes(1), Duration.ofMinutes(1), -1,
                null, null, null, null, null, 10))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 횟수나_메시지_수를_0으로_정하면_시작할_때_실패한다() {
        assertThatThrownBy(() -> new ReminderProperties("local", null, null, 0, null, null, null, null, null, 10))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ReminderProperties("local", null, null, 2, null, null, null, null, null, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 알_수_없는_타이머_값이면_REMINDER_TIMER를_알려_주며_실패한다() {
        assertThatThrownBy(() -> new ReminderProperties("eventbrige", null, null, null, null, null, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("REMINDER_TIMER")
                .hasMessageContaining("local")
                .hasMessageContaining("eventbridge");
    }

    @Test
    void 타이머_값은_대소문자를_가리지_않고_비우면_local이다() {
        assertThat(new ReminderProperties("EventBridge", null, null, null, null, null, null, null, null, null).timer())
                .isEqualToIgnoringCase("eventbridge");
        assertThat(new ReminderProperties(" ", null, null, null, null, null, null, null, null, null).timer())
                .isEqualTo("local");
    }

    @Test
    void 지연이_0이하이면_시작할_때_실패한다() {
        assertThatThrownBy(() -> new ReminderProperties("local", Duration.ZERO, Duration.ofMinutes(1), 2,
                null, null, null, null, null, 10))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ReminderProperties("local", Duration.ofMinutes(1), Duration.ofMinutes(-1), 2,
                null, null, null, null, null, 10))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
