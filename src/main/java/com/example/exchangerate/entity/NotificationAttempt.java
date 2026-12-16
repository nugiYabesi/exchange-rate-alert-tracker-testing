package com.example.exchangerate.entity;

import java.time.Instant;

/** One external delivery attempt recorded inside its notification request. */
public class NotificationAttempt {
    private int attemptNumber;
    private String status;
    private Instant timestamp;
    private String errorMessage;

    public int getAttemptNumber() { return attemptNumber; }
    public void setAttemptNumber(int attemptNumber) { this.attemptNumber = attemptNumber; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
}
