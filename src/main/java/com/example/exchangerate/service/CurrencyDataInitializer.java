package com.example.exchangerate.service;

import java.util.List;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.example.exchangerate.entity.Currency;
import com.example.exchangerate.repository.CurrencyRepository;

@Component
public class CurrencyDataInitializer implements ApplicationRunner {
    private static final List<String> STARTER_PAIRS = List.of(
            "USD/RWF",
            "EUR/RWF",
            "EUR/USD",
            "USD/JPY",
            "GBP/USD",
            "USD/CHF",
            "AUD/USD",
            "USD/CAD",
            "NZD/USD",
            "ZAR/NGN",
            "ZAR/KES",
            "ZAR/RWF",
            "KES/RWF");

    private final CurrencyRepository currencyRepository;

    public CurrencyDataInitializer(CurrencyRepository currencyRepository) {
        this.currencyRepository = currencyRepository;
    }

    @Override
    public void run(ApplicationArguments args) {
        for (String pair : STARTER_PAIRS) {
            if (!currencyRepository.findByNameIgnoreCase(pair).isEmpty()) {
                continue;
            }

            String[] codes = pair.split("/");
            Currency currency = new Currency();
            currency.setName(pair);
            currency.setBaseCurrency(codes[0]);
            currency.setQuoteCurrency(codes[1]);
            currency.setActive(true);
            currencyRepository.save(currency);
        }
    }
}
