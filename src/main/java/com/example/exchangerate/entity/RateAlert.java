package com.example.exchangerate.entity;

import java.time.LocalDate;
import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.DBRef;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "rateAlerts")
public class RateAlert {

    @Id
    private UUID id = UUID.randomUUID();

    private LocalDate expiryDate;

    private AlertStatus status;

    private String currencyPair;
    
    private double targetRate;

    private String direction;

    private String notificationChannel;

    private Double triggeringRate;

    private java.time.Instant triggeredAt;

    @DBRef
    private Subscriber subscriber;

    @DBRef
    private Analyst analyst;

    
public UUID getId() {
    return id;
}

public void setId(UUID id) {
    this.id = id;
}
    
public LocalDate getExpiryDate() {
    return expiryDate;
}

public void setExpiryDate(LocalDate expiryDate) {
    this.expiryDate = expiryDate;
}

public AlertStatus getStatus() {
    return status;
}

public void setStatus(AlertStatus status) {
    this.status = status;
}

public String getCurrencyPair() {
    return currencyPair;
}

public void setCurrencyPair(String currencyPair) {
    this.currencyPair = currencyPair;
}

public double getTargetRate() {
    return targetRate;
}

public void setTargetRate(double targetRate) {
    this.targetRate = targetRate;
}

public Subscriber getSubscriber() {
    return subscriber;
}

public void setSubscriber(Subscriber  subscriber) {
    this.subscriber = subscriber;
}

public Analyst getAnalyst() {
    return analyst;
}

public void setAnalyst(Analyst  analyst) {
    this.analyst = analyst;
}

public String getDirection() {
    return direction;
}

public void setDirection(String direction) {
    this.direction = direction;
}

public String getNotificationChannel() {
    return notificationChannel;
}

public void setNotificationChannel(String notificationChannel) {
    this.notificationChannel = notificationChannel;
}

public Double getTriggeringRate() {
    return triggeringRate;
}

public void setTriggeringRate(Double triggeringRate) {
    this.triggeringRate = triggeringRate;
}

public java.time.Instant getTriggeredAt() {
    return triggeredAt;
}

public void setTriggeredAt(java.time.Instant triggeredAt) {
    this.triggeredAt = triggeredAt;
}


}