package com.example.exchangerate.service;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.HashSet;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import com.example.exchangerate.entity.AlertStatus;
import com.example.exchangerate.entity.ExchangeRate;
import com.example.exchangerate.entity.RateAlert;
import com.example.exchangerate.repository.ExchangeRateRepository;
import com.example.exchangerate.repository.RateAlertRepository;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@Service
public class ExchangeRateService {
    private static final Logger log = LoggerFactory.getLogger(ExchangeRateService.class);
    private final ExchangeRateRepository rates;
    private final RateAlertRepository alerts;
    private final RestTemplate http;

    @Value("${app.rates.api-url:https://api.frankfurter.dev/v2/rate}")
    private String apiUrl;
    @Value("${app.rates.history-limit:100}")
    private int historyLimit;

    public ExchangeRateService(ExchangeRateRepository rates, RateAlertRepository alerts,
            RestTemplate exchangeRateRestTemplate) {
        this.rates = rates;
        this.alerts = alerts;
        this.http = exchangeRateRestTemplate;
    }

    public Optional<ExchangeRate> latest(String base, String quote) {
        return rates.findFirstByBaseCurrencyAndQuoteCurrencyOrderByTimestampDesc(code(base), code(quote));
    }

    public List<ExchangeRate> history(String base, String quote) {
        return rates.findByBaseCurrencyAndQuoteCurrencyOrderByTimestampDesc(
                code(base), code(quote), PageRequest.of(0, Math.max(1, historyLimit)));
    }

    public Set<String> pollActiveAlertPairs() {
        List<RateAlert> activeAlerts = alerts.findByStatus(AlertStatus.ACTIVE);
        Set<String> successfulPairs = new HashSet<>();
        activeAlerts.stream().map(RateAlert::getCurrencyPair).filter(pair -> pair != null && pair.contains("/"))
                .distinct().forEach(pair -> {
                    if (fetchPair(pair)) successfulPairs.add(pair);
                });
        return Set.copyOf(successfulPairs);
    }

    private boolean fetchPair(String pair) {
        String[] parts = pair.split("/", -1);
        if (parts.length != 2 || !parts[0].matches("[A-Z]{3}") || !parts[1].matches("[A-Z]{3}")) {
            log.error("Skipping invalid currency pair '{}' at {}", pair, Instant.now());
            return false;
        }
        Instant fetchedAt = Instant.now();
        try {
            String url = apiUrl.replaceAll("/$", "") + "/" + parts[0] + "/" + parts[1];
            ProviderRate response = http.getForObject(url, ProviderRate.class);
            if (response == null || response.rate == null || !Double.isFinite(response.rate) || response.rate <= 0) {
                throw new IllegalArgumentException("Provider returned a missing or non-positive rate");
            }
            ExchangeRate stored = new ExchangeRate();
            stored.setBaseCurrency(parts[0]);
            stored.setQuoteCurrency(parts[1]);
            stored.setRate(response.rate);
            stored.setTimestamp(fetchedAt);
            rates.save(stored);
            return true;
        } catch (RestClientException | IllegalArgumentException exception) {
            // Deliberately do not touch the stored rate or evaluate alerts for this pair on a failed fetch.
            log.error("Exchange rate fetch failed for {} at {}: {}", pair, fetchedAt, exception.getMessage());
            return false;
        } catch (Exception exception) {
            // Isolate failures per pair so one bad provider response or persistence error cannot stop the cycle.
            log.error("Exchange rate processing failed for {} at {}", pair, fetchedAt, exception);
            return false;
        }
    }

    private String code(String value) { return value.toUpperCase(Locale.ROOT); }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private static class ProviderRate {
        public Double rate;
    }
}
