package com.example.exchangerate.service;

import java.time.LocalDate;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.example.exchangerate.entity.AlertNotification;
import com.example.exchangerate.entity.AlertStatus;
import com.example.exchangerate.entity.RateAlert;
import com.example.exchangerate.repository.AlertNotificationRepository;
import com.example.exchangerate.repository.RateAlertRepository;

@Service
public class AlertNotificationService {

    @Autowired
    private AlertNotificationRepository alertNotificationRepository;

    @Autowired
    private RateAlertRepository rateAlertRepository;

    /** Queue one notification request for an alert that has just met its target. */
    public void requestNotification(RateAlert rateAlert, double triggeringRate, Instant requestedAt) {
        if (alertNotificationRepository.existsByRateAlertId(rateAlert.getId())) {
            return;
        }
        AlertNotification request = new AlertNotification();
        request.setRateAlert(rateAlert);
        request.setChannel(rateAlert.getNotificationChannel());
        request.setMessage("Exchange rate alert triggered: " + rateAlert.getCurrencyPair()
                + " is " + rateAlert.getDirection() + " target " + rateAlert.getTargetRate()
                + ". Triggering rate: " + triggeringRate + ". Time: " + requestedAt + ".");
        request.setRetryCount(0);
        request.setStatus("PENDING");
        request.setTimestamp(requestedAt);
        request.setNextAttemptAt(requestedAt);
        if (rateAlert.getSubscriber() != null) {
            request.setSubscriberCode(rateAlert.getSubscriber().getSubscriberCode());
        }
        alertNotificationRepository.save(request);
    }

    // E1: write an alert notification for a NOTIFIED rate alert
    public String save(UUID rateAlertId, AlertNotification alertNotification) {
        Optional<RateAlert> found = rateAlertRepository.findById(rateAlertId);
        if (found.isEmpty()) {
            return "The rate alert with that id does not exist";
        }
        RateAlert rateAlert = found.get();
        if (rateAlert.getStatus() != AlertStatus.NOTIFIED) {
            return "Alert notifications are only for NOTIFIED rate alerts";
        }
        // The service (not the client) sets the date and the link to the rate alert
        alertNotification.setSentDate(LocalDate.now());
        alertNotification.setRateAlert(rateAlert);
        alertNotification.setSubscriberCode(rateAlert.getSubscriber().getSubscriberCode());
        alertNotificationRepository.save(alertNotification);
        return "Alert notification saved successfully";
    }

    // Return all alert notifications (handy to find ids for testing)
    public List<AlertNotification> getAll() {
        return alertNotificationRepository.findAll();
    }

    // E2: history of a subscriber, newest first
    public List<AlertNotification> getHistory(String subscriberCode) {
        return alertNotificationRepository.findBySubscriberCodeOrderByTimestampDesc(subscriberCode);
    }

    // E3: delete an alert notification
    public String delete(UUID id) {
        if (!alertNotificationRepository.existsById(id)) {
            return "The alert notification with that id does not exist";
        }
        alertNotificationRepository.deleteById(id);
        return "Alert notification deleted successfully";
    }
}
