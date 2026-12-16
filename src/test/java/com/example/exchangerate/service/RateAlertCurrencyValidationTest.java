package com.example.exchangerate.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.example.exchangerate.entity.AlertNotification;
import com.example.exchangerate.entity.Currency;
import com.example.exchangerate.entity.RateAlert;
import com.example.exchangerate.entity.Subscriber;
import com.example.exchangerate.repository.AlertNotificationRepository;
import com.example.exchangerate.repository.CurrencyRepository;
import com.example.exchangerate.repository.RateAlertRepository;

@ExtendWith(MockitoExtension.class)
class RateAlertCurrencyValidationTest {
    @Mock
    private RateAlertRepository rateAlertRepository;

    @Mock
    private AlertNotificationRepository alertNotificationRepository;

    @Mock
    private CurrencyRepository currencyRepository;

    private RateAlertService rateAlertService;
    private Subscriber subscriber;

    @BeforeEach
    void setUp() {
        rateAlertService = new RateAlertService();
        ReflectionTestUtils.setField(rateAlertService, "rateAlertRepository", rateAlertRepository);
        ReflectionTestUtils.setField(rateAlertService, "alertNotificationRepository", alertNotificationRepository);
        ReflectionTestUtils.setField(rateAlertService, "currencyRepository", currencyRepository);

        subscriber = new Subscriber();
    }

    @Test
    void rejectsAlertsForUnknownOrInactivePairs() {
        Currency inactivePair = new Currency();
        inactivePair.setName("USD/RWF");
        inactivePair.setActive(false);
        when(currencyRepository.findByNameIgnoreCase("USD/RWF")).thenReturn(List.of(inactivePair));

        String result = rateAlertService.save(newAlert(), subscriber);

        assertEquals("Currency pair is unknown or inactive", result);
        verify(rateAlertRepository, never()).save(any(RateAlert.class));
    }

    @Test
    void acceptsAlertsForActivePairs() {
        Currency activePair = new Currency();
        activePair.setName("USD/RWF");
        activePair.setActive(true);
        when(currencyRepository.findByNameIgnoreCase("USD/RWF")).thenReturn(List.of(activePair));
        when(rateAlertRepository.existsActiveDuplicate(
                subscriber.getId(), "USD/RWF", 1.25, "ABOVE")).thenReturn(false);

        String result = rateAlertService.save(newAlert(), subscriber);

        assertEquals("Rate alert saved successfully", result);
        verify(rateAlertRepository).save(any(RateAlert.class));
    }

    private RateAlert newAlert() {
        RateAlert alert = new RateAlert();
        alert.setSubscriber(subscriber);
        alert.setCurrencyPair(" usd/rwf ");
        alert.setTargetRate(1.25);
        alert.setDirection("ABOVE");
        alert.setNotificationChannel("EMAIL");
        alert.setExpiryDate(LocalDate.now().plusDays(30));
        return alert;
    }
}
