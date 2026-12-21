package com.librarymanagement.notification;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class NotificationScheduler {

    private final NotificationService notificationService;

    public NotificationScheduler(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Scheduled(
            cron = "${app.notifications.reminder-cron:0 0 8 * * *}",
            zone = "${app.timezone:Asia/Kolkata}"
    )
    public void sendSubscriptionReminders() {
        notificationService.sendExpiryReminders();
    }
}
