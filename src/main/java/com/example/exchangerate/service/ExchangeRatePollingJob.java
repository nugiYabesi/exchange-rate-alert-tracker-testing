package com.example.exchangerate.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ExchangeRatePollingJob {
    private final ExchangeRateService exchangeRateService;
    private final AlertEvaluationService alertEvaluationService;

    public ExchangeRatePollingJob(ExchangeRateService exchangeRateService,
            AlertEvaluationService alertEvaluationService) {
        this.exchangeRateService = exchangeRateService;
        this.alertEvaluationService = alertEvaluationService;
    }

    @Scheduled(fixedDelayString = "${app.alert-evaluation.interval-ms:${app.rates.poll-interval-ms:60000}}")
    public void poll() {
        var successfullyFetchedPairs = exchangeRateService.pollActiveAlertPairs();
        alertEvaluationService.evaluateActiveAlerts(successfullyFetchedPairs);
    }
}
