package com.example.exchangerate.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import com.example.exchangerate.entity.Currency;
import com.example.exchangerate.entity.Subscriber;
import com.example.exchangerate.service.AuthService;
import com.example.exchangerate.service.CurrencyService;

@ExtendWith(MockitoExtension.class)
class CurrencyControllerTest {
    @Mock
    private CurrencyService currencyService;

    @Mock
    private AuthService authService;

    private CurrencyController controller;

    @BeforeEach
    void setUp() {
        controller = new CurrencyController();
        ReflectionTestUtils.setField(controller, "currencyService", currencyService);
        ReflectionTestUtils.setField(controller, "authService", authService);
    }

    @Test
    void rejectsCurrencyCreationForUnauthenticatedVisitors() {
        when(authService.getSession(null)).thenReturn(Optional.empty());

        var response = controller.save(null, new Currency());

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        verify(currencyService, never()).save(any(Currency.class));
    }

    @Test
    void rejectsCurrencyCreationForRegularUsers() {
        Subscriber subscriber = new Subscriber();
        subscriber.setRole("USER");
        when(authService.getSession("Bearer user-token")).thenReturn(Optional.of(subscriber));

        var response = controller.save("Bearer user-token", new Currency());

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        verify(currencyService, never()).save(any(Currency.class));
    }

    @Test
    void allowsAdminsToCreateCurrencyPairs() {
        Subscriber admin = new Subscriber();
        admin.setRole("ADMIN");
        when(authService.getSession("Bearer admin-token")).thenReturn(Optional.of(admin));
        when(currencyService.save(any(Currency.class))).thenReturn("Currency saved successfully");

        var response = controller.save("Bearer admin-token", new Currency());

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        verify(currencyService).save(any(Currency.class));
    }
}
