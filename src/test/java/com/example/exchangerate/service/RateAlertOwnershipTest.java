package com.example.exchangerate.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.example.exchangerate.entity.AlertNotification;
import com.example.exchangerate.entity.AlertStatus;
import com.example.exchangerate.entity.Currency;
import com.example.exchangerate.entity.RateAlert;
import com.example.exchangerate.entity.Subscriber;
import com.example.exchangerate.repository.AlertNotificationRepository;
import com.example.exchangerate.repository.CurrencyRepository;
import com.example.exchangerate.repository.RateAlertRepository;

@ExtendWith(MockitoExtension.class)
class RateAlertOwnershipTest {
    @Mock
    private RateAlertRepository rateAlertRepository;

    @Mock
    private AlertNotificationRepository alertNotificationRepository;

    @Mock
    private CurrencyRepository currencyRepository;

    private RateAlertService service;
    private Subscriber subscriber;

    @BeforeEach
    void setUp() {
        service = new RateAlertService();
        ReflectionTestUtils.setField(service, "rateAlertRepository", rateAlertRepository);
        ReflectionTestUtils.setField(service, "alertNotificationRepository", alertNotificationRepository);
        ReflectionTestUtils.setField(service, "currencyRepository", currencyRepository);
        subscriber = new Subscriber();
    }

    @Test
    void createsAlertForSessionUserInsteadOfRequestSubscriber() {
        Subscriber requestSubscriber = new Subscriber();
        RateAlert alert = new RateAlert();
        alert.setSubscriber(requestSubscriber);
        alert.setCurrencyPair("USD/RWF");
        alert.setTargetRate(1.25);
        alert.setDirection("ABOVE");
        alert.setNotificationChannel("EMAIL");
        when(currencyRepository.findByNameIgnoreCase("USD/RWF")).thenReturn(List.of(activePair()));
        when(rateAlertRepository.existsActiveDuplicate(
                subscriber.getId(), "USD/RWF", 1.25, "ABOVE")).thenReturn(false);

        assertEquals("Rate alert saved successfully", service.save(alert, subscriber));
        verify(rateAlertRepository).save(alert);
        assertEquals(subscriber, alert.getSubscriber());
        assertEquals(AlertStatus.ACTIVE, alert.getStatus());
    }

    @Test
    void refusesToReadOrDeleteAnotherUsersAlert() {
        RateAlert alert = new RateAlert();
        when(rateAlertRepository.findOwnedById(alert.getId(), subscriber.getId()))
                .thenReturn(Optional.empty());

        assertEquals(Optional.empty(), service.getById(alert.getId(), subscriber.getId()));
        assertEquals("The rate alert with that id does not exist",
                service.delete(alert.getId(), subscriber.getId()));
        verify(alertNotificationRepository, never()).findByRateAlertId(alert.getId());
        verify(rateAlertRepository, never()).deleteById(alert.getId());
    }

    @Test
    void deletesLinkedNotificationsWhenDeletingOwnedAlert() {
        RateAlert alert = new RateAlert();
        AlertNotification notification = new AlertNotification();
        when(rateAlertRepository.findOwnedById(alert.getId(), subscriber.getId()))
                .thenReturn(Optional.of(alert));
        when(alertNotificationRepository.findByRateAlertId(alert.getId()))
                .thenReturn(List.of(notification));

        assertEquals("Rate alert deleted successfully", service.delete(alert.getId(), subscriber.getId()));
        verify(alertNotificationRepository).delete(notification);
        verify(rateAlertRepository).deleteById(alert.getId());
    }

    @Test
    void updatesOnlyTheRateAndDirectionOfAnOwnedActiveAlert() {
        RateAlert alert = new RateAlert();
        alert.setStatus(AlertStatus.ACTIVE);
        alert.setCurrencyPair("USD/RWF");
        alert.setTargetRate(1.25);
        alert.setDirection("ABOVE");
        RateAlert update = new RateAlert();
        update.setTargetRate(2.0);
        update.setDirection("BELOW");
        when(rateAlertRepository.findOwnedById(alert.getId(), subscriber.getId()))
                .thenReturn(Optional.of(alert));
        when(currencyRepository.findByNameIgnoreCase("USD/RWF")).thenReturn(List.of(activePair()));
        when(rateAlertRepository.existsOtherActiveDuplicate(
                subscriber.getId(), "USD/RWF", 2.0, "BELOW", alert.getId())).thenReturn(false);

        assertEquals("Rate alert updated successfully",
                service.update(alert.getId(), update, subscriber.getId()));
        assertEquals(2.0, alert.getTargetRate());
        assertEquals("BELOW", alert.getDirection());
        verify(rateAlertRepository).save(alert);
    }

    private Currency activePair() {
        Currency currency = new Currency();
        currency.setName("USD/RWF");
        currency.setActive(true);
        return currency;
    }
}
