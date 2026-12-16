package com.example.exchangerate.service;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.example.exchangerate.entity.AlertStatus;
import com.example.exchangerate.entity.ExchangeRate;
import com.example.exchangerate.entity.RateAlert;
import com.example.exchangerate.repository.ExchangeRateRepository;
import com.example.exchangerate.repository.RateAlertRepository;

@Service
public class AlertEvaluationService {
    private static final Logger log = LoggerFactory.getLogger(AlertEvaluationService.class);

    private final RateAlertRepository alerts;
    private final ExchangeRateRepository rates;
    private final AlertNotificationService notifications;

    public AlertEvaluationService(RateAlertRepository alerts, ExchangeRateRepository rates,
            AlertNotificationService notifications) {
        this.alerts = alerts;
        this.rates = rates;
        this.notifications = notifications;
    }

    /**
     * Evaluates only pairs fetched successfully in this polling cycle. This preserves the retrieval
     * requirement to skip alert evaluation for a pair whose current fetch failed, while evaluating
     * against the latest persisted rate for every other active alert.
     */
    public void evaluateActiveAlerts(Set<String> successfullyFetchedPairs) {
        List<RateAlert> activeAlerts = alerts.findByStatus(AlertStatus.ACTIVE);
        for (RateAlert alert : activeAlerts) {
            String pair = alert.getCurrencyPair();
            try {
                if (alert.getStatus() != AlertStatus.ACTIVE || pair == null
                        || !successfullyFetchedPairs.contains(pair)) {
                    continue;
                }
                String[] currencies = pair.split("/", -1);
                if (currencies.length != 2) {
                    throw new IllegalArgumentException("Invalid currency pair: " + pair);
                }
                ExchangeRate latest = rates.findFirstByBaseCurrencyAndQuoteCurrencyOrderByTimestampDesc(
                        currencies[0], currencies[1]).orElse(null);
                if (latest == null) continue;

                boolean met = "ABOVE".equalsIgnoreCase(alert.getDirection())
                        ? latest.getRate() > alert.getTargetRate()
                        : "BELOW".equalsIgnoreCase(alert.getDirection())
                                && latest.getRate() < alert.getTargetRate();
                if (!met) continue;

                Instant triggeredAt = Instant.now();
                alert.setTriggeringRate(latest.getRate());
                alert.setTriggeredAt(triggeredAt);
                alert.setStatus(AlertStatus.TRIGGERED);

                // Persist an idempotent notification request before the status update. If either
                // write fails, a later cycle can safely retry without queuing a second request.
                notifications.requestNotification(alert, latest.getRate(), triggeredAt);
                alerts.save(alert);
            } catch (Exception exception) {
                log.error("Alert evaluation failed for alert {} (pair {}) at {}: {}",
                        alert.getId(), pair, Instant.now(), exception.getMessage(), exception);
            }
        }
    }
}
