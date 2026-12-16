package com.example.exchangerate.service;

import java.time.LocalDate;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.example.exchangerate.entity.AlertStatus;
import com.example.exchangerate.entity.RateAlert;
import com.example.exchangerate.entity.Subscriber;
import com.example.exchangerate.repository.AlertNotificationRepository;
import com.example.exchangerate.repository.RateAlertRepository;

@Service
public class DashboardService {

    @Autowired
    private RateAlertRepository rateAlertRepository;

    @Autowired
    private AlertNotificationRepository alertNotificationRepository;

    public Map<String, Long> getSummary(Subscriber subscriber) {
        List<RateAlert> userAlerts = rateAlertRepository.findBySubscriberId(subscriber.getId());
        // LinkedHashMap keeps the keys in the order we put them
        Map<String, Long> summary = new LinkedHashMap<>();
        summary.put("alertsExpiringToday", userAlerts.stream()
                .filter(alert -> LocalDate.now().equals(alert.getExpiryDate())).count());
        summary.put("active", userAlerts.stream().filter(alert -> alert.getStatus() == AlertStatus.ACTIVE).count());
        summary.put("triggered", userAlerts.stream()
                .filter(alert -> alert.getStatus() == AlertStatus.TRIGGERED).count());
        summary.put("alertNotifications", alertNotificationRepository
                .countBySubscriberCode(subscriber.getSubscriberCode()));
        return summary;
    }
}
