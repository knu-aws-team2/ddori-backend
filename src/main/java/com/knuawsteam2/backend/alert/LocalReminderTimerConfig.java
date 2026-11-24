package com.knuawsteam2.backend.alert;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.TaskScheduler;

/** guardian.reminder.timer 가 local 이거나 없을 때만 메모리 타이머를 쓴다. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "guardian.reminder", name = "timer", havingValue = "local", matchIfMissing = true)
public class LocalReminderTimerConfig {

    @Bean
    ReminderTimer localReminderTimer(TaskScheduler taskScheduler, AlertReminderService service) {
        return new LocalReminderTimer(taskScheduler, service);
    }
}
