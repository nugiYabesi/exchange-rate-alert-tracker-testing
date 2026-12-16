package com.example.exchangerate.service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.example.exchangerate.entity.AlertNotification;
import com.example.exchangerate.entity.AlertStatus;
import com.example.exchangerate.entity.Currency;
import com.example.exchangerate.entity.ExchangeRate;
import com.example.exchangerate.entity.RateAlert;
import com.example.exchangerate.entity.Subscriber;
import com.example.exchangerate.repository.AlertNotificationRepository;
import com.example.exchangerate.repository.CurrencyRepository;
import com.example.exchangerate.repository.ExchangeRateRepository;
import com.example.exchangerate.repository.RateAlertRepository;
import com.example.exchangerate.repository.SubscriberRepository;

/** Optional local walkthrough data. Enable only for a development database. */
@Component
@ConditionalOnProperty(name = "app.demo-data.enabled", havingValue = "true")
public class DemoDataInitializer implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoDataInitializer.class);
    public static final String DEMO_EMAIL = "demo.user@example.com";
    public static final String DEMO_PASSWORD = "DemoRate123!";
    private static final String DEMO_PAIR = "EUR/USD";

    private final AuthService authService;
    private final SubscriberRepository subscribers;
    private final CurrencyRepository currencies;
    private final ExchangeRateRepository rates;
    private final RateAlertRepository alerts;
    private final AlertNotificationRepository notifications;

    public DemoDataInitializer(AuthService authService, SubscriberRepository subscribers,
            CurrencyRepository currencies, ExchangeRateRepository rates, RateAlertRepository alerts,
            AlertNotificationRepository notifications) {
        this.authService = authService;
        this.subscribers = subscribers;
        this.currencies = currencies;
        this.rates = rates;
        this.alerts = alerts;
        this.notifications = notifications;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (subscribers.findByEmailIgnoreCase(DEMO_EMAIL).isPresent()) {
            log.info("Demo data already exists; skipping demo seed.");
            return;
        }

        ensurePairExists();
        Subscriber subscriber = new Subscriber();
        subscriber.setFirstName("Demo User");
        subscriber.setEmail(DEMO_EMAIL);
        subscriber.setCountry("Demo");
        Map<String, Object> registration = authService.register(subscriber, DEMO_PASSWORD);
        if (registration.containsKey("error")) {
            throw new IllegalStateException("Could not create demo account: " + registration.get("error"));
        }
        Subscriber savedSubscriber = subscribers.findByEmailIgnoreCase(DEMO_EMAIL)
                .orElseThrow(() -> new IllegalStateException("Demo account was not persisted"));

        Instant now = Instant.now();
        saveRate(1.07, now.minusSeconds(172800));
        saveRate(1.08, now.minusSeconds(86400));
        saveRate(1.09, now);

        RateAlert aboveStillActive = createAlert(savedSubscriber, AlertStatus.ACTIVE, "ABOVE", 2.0);
        RateAlert belowStillActive = createAlert(savedSubscriber, AlertStatus.ACTIVE, "BELOW", 1.0);
        RateAlert alreadyTriggered = createAlert(savedSubscriber, AlertStatus.TRIGGERED, "ABOVE", 1.05);
        alreadyTriggered.setTriggeringRate(1.09);
        alreadyTriggered.setTriggeredAt(now.minusSeconds(1800));
        alerts.save(alreadyTriggered);
        RateAlert paused = createAlert(savedSubscriber, AlertStatus.PAUSED, "ABOVE", 1.5);
        alerts.save(paused);

        AlertNotification notification = new AlertNotification();
        notification.setRateAlert(alreadyTriggered);
        notification.setSubscriberCode(savedSubscriber.getSubscriberCode());
        notification.setChannel(alreadyTriggered.getNotificationChannel());
        notification.setMessage("Exchange rate alert triggered: EUR/USD is ABOVE target 1.05. "
                + "Triggering rate: 1.09. Time: " + alreadyTriggered.getTriggeredAt() + ".");
        notification.setStatus("PENDING");
        notification.setRetryCount(0);
        notification.setTimestamp(alreadyTriggered.getTriggeredAt());
        notifications.save(notification);

        log.info("Seeded demo account and EUR/USD walkthrough data. Demo credentials are documented in README.");
    }

    private void ensurePairExists() {
        List<Currency> found = currencies.findByNameIgnoreCase(DEMO_PAIR);
        Currency currency;
        if (found.isEmpty()) {
            currency = new Currency();
            currency.setName(DEMO_PAIR);
            currency.setBaseCurrency("EUR");
            currency.setQuoteCurrency("USD");
        } else {
            currency = found.get(0);
        }
        currency.setActive(true);
        currencies.save(currency);
    }

    private void saveRate(double value, Instant timestamp) {
        ExchangeRate rate = new ExchangeRate();
        rate.setBaseCurrency("EUR");
        rate.setQuoteCurrency("USD");
        rate.setRate(value);
        rate.setTimestamp(timestamp);
        rates.save(rate);
    }

    private RateAlert createAlert(Subscriber subscriber, AlertStatus status, String direction, double target) {
        RateAlert alert = new RateAlert();
        alert.setSubscriber(subscriber);
        alert.setCurrencyPair(DEMO_PAIR);
        alert.setStatus(status);
        alert.setExpiryDate(LocalDate.now().plusDays(30));
        alert.setDirection(direction);
        alert.setTargetRate(target);
        alert.setNotificationChannel("EMAIL");
        return alerts.save(alert);
    }
}
