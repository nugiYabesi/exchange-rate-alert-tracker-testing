package com.example.exchangerate.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.exchangerate.entity.Currency;
import com.example.exchangerate.repository.CurrencyRepository;

@ExtendWith(MockitoExtension.class)
class CurrencyDataInitializerTest {
    @Mock
    private CurrencyRepository currencyRepository;

    private final Map<String, Currency> storedPairs = new HashMap<>();
    private CurrencyDataInitializer initializer;

    @BeforeEach
    void setUp() {
        initializer = new CurrencyDataInitializer(currencyRepository);
        when(currencyRepository.findByNameIgnoreCase(anyString()))
                .thenAnswer(invocation -> {
                    Currency existing = storedPairs.get(invocation.getArgument(0));
                    return existing == null ? List.of() : List.of(existing);
                });
        when(currencyRepository.save(any(Currency.class))).thenAnswer(invocation -> {
            Currency currency = invocation.getArgument(0);
            storedPairs.put(currency.getName(), currency);
            return currency;
        });
    }

    @Test
    void seedsThirteenActivePairsOnlyOnce() {
        initializer.run(null);
        initializer.run(null);

        assertEquals(13, storedPairs.size());
        assertTrue(storedPairs.values().stream().allMatch(Currency::isActive));
        assertTrue(storedPairs.containsKey("USD/RWF"));
        assertTrue(storedPairs.containsKey("KES/RWF"));
        verify(currencyRepository, times(13)).save(any(Currency.class));
    }

    @Test
    void keepsAnExistingDeactivatedPairInactive() {
        Currency deactivatedPair = new Currency();
        deactivatedPair.setName("USD/RWF");
        deactivatedPair.setBaseCurrency("USD");
        deactivatedPair.setQuoteCurrency("RWF");
        deactivatedPair.setActive(false);
        storedPairs.put(deactivatedPair.getName(), deactivatedPair);

        initializer.run(null);

        assertFalse(storedPairs.get("USD/RWF").isActive());
        assertEquals(13, storedPairs.size());
        verify(currencyRepository, times(12)).save(any(Currency.class));
    }
}
