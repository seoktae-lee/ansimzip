package kr.ansimzip.timeline.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** 테스트에서는 ansimzip.notification.scheduler=false 로 끄고 tick을 직접 부른다. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(
        name = "ansimzip.notification.scheduler",
        havingValue = "true",
        matchIfMissing = true)
public class NotificationScheduler {
    private final NotificationService notifications;

    public NotificationScheduler(NotificationService notifications) {
        this.notifications = notifications;
    }

    @Scheduled(cron = "0 * * * * *", zone = "Asia/Seoul")
    public void everyMinute() {
        notifications.tick();
    }
}
