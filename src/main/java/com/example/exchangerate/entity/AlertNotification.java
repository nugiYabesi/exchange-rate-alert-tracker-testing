package com.example.exchangerate.entity;

import java.time.LocalDate;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.DBRef;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "alertNotifications")
public class AlertNotification {

    @Id
    private UUID id = UUID.randomUUID();

    private String channel;

    private String message;

    private int retryCount;

    private LocalDate sentDate;

    private String subscriberCode;

    private String status = "FAILED";

    private java.time.Instant timestamp;

    private java.time.Instant nextAttemptAt;

    private List<NotificationAttempt> attempts = new ArrayList<>();

    @DBRef
    private RateAlert rateAlert;

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getChannel() {
        return channel;
    }

    public void setChannel(String channel) {
        this.channel = channel;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public int getRetryCount() {
        return retryCount;
    }

    public void setRetryCount(int retryCount) {
        this.retryCount = retryCount;
    }

    public LocalDate getSentDate() {
        return sentDate;
    }

    public void setSentDate(LocalDate sentDate) {
        this.sentDate = sentDate;
    }

    public RateAlert getRateAlert() {
        return rateAlert;
    }

    public void setRateAlert(RateAlert rateAlert) {
        this.rateAlert = rateAlert;
    }

    public String getSubscriberCode() {
        return subscriberCode;
    }

    public void setSubscriberCode(String subscriberCode) {
        this.subscriberCode = subscriberCode;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public java.time.Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(java.time.Instant timestamp) {
        this.timestamp = timestamp;
    }

    public java.time.Instant getNextAttemptAt() {
        return nextAttemptAt;
    }

    public void setNextAttemptAt(java.time.Instant nextAttemptAt) {
        this.nextAttemptAt = nextAttemptAt;
    }

    public List<NotificationAttempt> getAttempts() {
        return attempts;
    }

    public void setAttempts(List<NotificationAttempt> attempts) {
        this.attempts = attempts == null ? new ArrayList<>() : attempts;
    }
}
