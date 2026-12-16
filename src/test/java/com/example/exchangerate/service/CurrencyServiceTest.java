package com.example.exchangerate.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.example.exchangerate.entity.Currency;
import com.example.exchangerate.repository.AnalystRepository;
import com.example.exchangerate.repository.CurrencyRepository;

@ExtendWith(MockitoExtension.class)
class CurrencyServiceTest {
    @Mock
    private CurrencyRepository currencyRepository;

    @Mock
    private AnalystRepository analystRepository;

    private CurrencyService currencyService;

    @BeforeEach
    void setUp() {
        currencyService = new CurrencyService();
        ReflectionTestUtils.setField(currencyService, "currencyRepository", currencyRepository);
        ReflectionTestUtils.setField(currencyService, "analystRepository", analystRepository);
    }

    @Test
    void rejectsInvalidCurrencyCodes() {
        Currency currency = new Currency();
        currency.setBaseCurrency("US1");
        currency.setQuoteCurrency("RWF");

        assertEquals("Base and quote currency codes must be valid three-letter ISO 4217 codes",
                currencyService.save(currency));
        verify(currencyRepository, never()).save(any(Currency.class));
    }

    @Test
    void rejectsDuplicateCurrencyPairs() {
        Currency existing = new Currency();
        existing.setName("USD/RWF");
        when(currencyRepository.findByNameIgnoreCase("USD/RWF")).thenReturn(List.of(existing));

        Currency duplicate = new Currency();
        duplicate.setBaseCurrency("usd");
        duplicate.setQuoteCurrency("rwf");

        assertEquals("Currency pair already exists", currencyService.save(duplicate));
        verify(currencyRepository, never()).save(any(Currency.class));
    }

    @Test
    void normalizesAndSavesValidCurrencyPairsAsActive() {
        when(currencyRepository.findByNameIgnoreCase("USD/RWF")).thenReturn(List.of());
        when(currencyRepository.save(any(Currency.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Currency currency = new Currency();
        currency.setBaseCurrency(" usd ");
        currency.setQuoteCurrency("rwf");

        assertEquals("Currency saved successfully", currencyService.save(currency));
        assertEquals("USD/RWF", currency.getName());
        assertEquals("USD", currency.getBaseCurrency());
        assertEquals("RWF", currency.getQuoteCurrency());
        org.junit.jupiter.api.Assertions.assertTrue(currency.isActive());
    }
}
