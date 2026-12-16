package com.example.exchangerate.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class NotificationDispatchJob {
    private final NotificationDeliveryService deliveryService;

    public NotificationDispatchJob(NotificationDeliveryService deliveryService) {
        this.deliveryService = deliveryService;
    }

    @Scheduled(fixedDelayString = "${app.notifications.dispatch-interval-ms:10000}")
    public void dispatch() {
        deliveryService.dispatchDueNotifications();
    }
}
