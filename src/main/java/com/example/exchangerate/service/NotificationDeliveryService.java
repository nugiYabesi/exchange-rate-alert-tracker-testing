package com.example.exchangerate.service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import com.example.exchangerate.entity.AlertNotification;
import com.example.exchangerate.entity.AlertStatus;
import com.example.exchangerate.entity.NotificationAttempt;
import com.example.exchangerate.entity.RateAlert;
import com.example.exchangerate.repository.AlertNotificationRepository;
import com.example.exchangerate.repository.RateAlertRepository;

@Service
public class NotificationDeliveryService {
    private static final Logger log = LoggerFactory.getLogger(NotificationDeliveryService.class);

    private final AlertNotificationRepository notifications;
    private final RateAlertRepository alerts;
    private final JavaMailSender mailSender;
    private final RestTemplate http;

    @Value("${app.mail.from:}")
    private String mailFrom;
    @Value("${app.notifications.max-retries:3}")
    private int maxRetries;
    @Value("${app.notifications.retry-delay-ms:60000}")
    private long retryDelayMs;
    @Value("${app.notifications.twilio.account-sid:}")
    private String twilioAccountSid;
    @Value("${app.notifications.twilio.auth-token:}")
    private String twilioAuthToken;
    @Value("${app.notifications.twilio.from:}")
    private String twilioFrom;

    public NotificationDeliveryService(AlertNotificationRepository notifications, RateAlertRepository alerts,
            JavaMailSender mailSender,
            @Qualifier("exchangeRateRestTemplate") RestTemplate http) {
        this.notifications = notifications;
        this.alerts = alerts;
        this.mailSender = mailSender;
        this.http = http;
    }

    public void dispatchDueNotifications() {
        List<AlertNotification> queued;
        try {
            queued = notifications.findByStatusIn(List.of("PENDING", "FAILED"));
        } catch (Exception exception) {
            log.error("Unable to load pending notification requests: {}", exception.getMessage(), exception);
            return;
        }

        Instant now = Instant.now();
        for (AlertNotification notification : queued) {
            try {
                if (notification.getNextAttemptAt() != null && notification.getNextAttemptAt().isAfter(now)) {
                    continue;
                }
                int maxAttempts = Math.max(1, maxRetries + 1);
                int attemptNumber = notification.getAttempts().size() + 1;
                if (attemptNumber > maxAttempts) continue;
                deliver(notification, attemptNumber);
            } catch (Exception exception) {
                // Isolate each request so a malformed destination or provider outage cannot stop the queue.
                log.error("Notification dispatch failed for request {}: {}",
                        notification.getId(), exception.getMessage(), exception);
            }
        }
    }

    private void deliver(AlertNotification notification, int attemptNumber) {
        Instant attemptedAt = Instant.now();
        NotificationAttempt attempt = new NotificationAttempt();
        attempt.setAttemptNumber(attemptNumber);
        attempt.setTimestamp(attemptedAt);

        RateAlert alert = notification.getRateAlert();
        try {
            if (alert == null) throw new IllegalStateException("Notification has no linked alert");
            String channel = notification.getChannel() == null
                    ? "" : notification.getChannel().toUpperCase(Locale.ROOT);
            if ("EMAIL".equals(channel)) {
                sendEmail(alert, notification.getMessage());
            } else if ("SMS".equals(channel)) {
                sendSms(alert, notification.getMessage());
            } else {
                throw new IllegalArgumentException("Unsupported notification channel: " + channel);
            }

        } catch (Exception exception) {
            attempt.setStatus("FAILED");
            attempt.setErrorMessage(errorText(exception));
            notification.getAttempts().add(attempt);
            notification.setStatus("FAILED");
            notification.setRetryCount(Math.max(0, attemptNumber - 1));
            notification.setTimestamp(attemptedAt);
            notification.setNextAttemptAt(attemptedAt.plusMillis(retryDelay(attemptNumber)));
            notifications.save(notification);
            log.error("Notification attempt {} failed for alert {} through {} at {}: {}",
                    attemptNumber,
                    notification.getRateAlert() == null ? "unknown" : notification.getRateAlert().getId(),
                    notification.getChannel(), attemptedAt, exception.getMessage(), exception);
            return;
        }

        attempt.setStatus("SENT");
        notification.getAttempts().add(attempt);
        notification.setStatus("SENT");
        notification.setSentDate(LocalDate.now());
        notification.setRetryCount(Math.max(0, attemptNumber - 1));
        notification.setTimestamp(attemptedAt);
        notification.setNextAttemptAt(null);
        try {
            notifications.save(notification);
        } catch (Exception exception) {
            // Delivery succeeded. Log a persistence failure without turning the successful send
            // into a failed attempt that could cause the user to receive a duplicate message.
            log.error("Message was sent but attempt record {} could not be saved: {}",
                    notification.getId(), exception.getMessage(), exception);
            return;
        }

        if (alert != null && alert.getStatus() == AlertStatus.TRIGGERED) {
            try {
                alert.setStatus(AlertStatus.NOTIFIED);
                alerts.save(alert);
            } catch (Exception exception) {
                log.error("Message was sent but alert {} could not be marked NOTIFIED: {}",
                        alert.getId(), exception.getMessage(), exception);
            }
        }
    }

    private void sendEmail(RateAlert alert, String body) {
        if (mailFrom == null || mailFrom.isBlank()) {
            throw new IllegalStateException("MAIL_FROM is required to send alert email");
        }
        if (alert.getSubscriber() == null) throw new IllegalStateException("Alert has no subscriber");
        String recipient = alert.getSubscriber().getNotificationEmail();
        if (recipient == null || recipient.isBlank()) recipient = alert.getSubscriber().getEmail();
        if (recipient == null || recipient.isBlank()) {
            throw new IllegalStateException("Subscriber has no notification email address");
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailFrom);
        message.setTo(recipient);
        message.setSubject("Exchange rate alert: " + alert.getCurrencyPair());
        message.setText(body);
        mailSender.send(message);
    }

    private void sendSms(RateAlert alert, String body) {
        if (twilioAccountSid == null || twilioAccountSid.isBlank()
                || twilioAuthToken == null || twilioAuthToken.isBlank()
                || twilioFrom == null || twilioFrom.isBlank()) {
            throw new IllegalStateException(
                    "SMS delivery requires TWILIO_ACCOUNT_SID, TWILIO_AUTH_TOKEN, and TWILIO_FROM");
        }
        if (alert.getSubscriber() == null || alert.getSubscriber().getPhoneNumber() == null
                || alert.getSubscriber().getPhoneNumber().isBlank()) {
            throw new IllegalStateException("Subscriber has no phone number for SMS delivery");
        }

        String url = "https://api.twilio.com/2010-04-01/Accounts/" + twilioAccountSid + "/Messages.json";
        HttpHeaders headers = new HttpHeaders();
        headers.setBasicAuth(twilioAccountSid, twilioAuthToken);
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("To", alert.getSubscriber().getPhoneNumber());
        form.add("From", twilioFrom);
        form.add("Body", body);
        http.postForEntity(url, new HttpEntity<>(form, headers), String.class);
    }

    private long retryDelay(int attemptNumber) {
        long baseDelay = Math.min(86_400_000L, Math.max(1000, retryDelayMs));
        int exponent = Math.min(20, Math.max(0, attemptNumber - 1));
        try {
            return Math.min(86_400_000L, Math.multiplyExact(baseDelay, 1L << exponent));
        } catch (ArithmeticException exception) {
            return Long.MAX_VALUE;
        }
    }

    private String errorText(Exception exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getSimpleName() : message;
    }
}
