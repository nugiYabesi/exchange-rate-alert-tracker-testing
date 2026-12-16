package com.example.exchangerate.service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.example.exchangerate.entity.Currency;
import com.example.exchangerate.repository.AnalystRepository;
import com.example.exchangerate.repository.CurrencyRepository;


@Service 
public class CurrencyService {

    @Autowired 
    private CurrencyRepository currencyRepository;

    @Autowired
    private AnalystRepository analystRepository;

    // save a new currency and return a message
   public String save(Currency currency){
    String baseCurrency = currency.getBaseCurrency() == null ? "" : currency.getBaseCurrency().trim();
    String quoteCurrency = currency.getQuoteCurrency() == null ? "" : currency.getQuoteCurrency().trim();
    if (!isValidCurrencyCode(baseCurrency) || !isValidCurrencyCode(quoteCurrency)) {
        return "Base and quote currency codes must be valid three-letter ISO 4217 codes";
    }
    String pairName = baseCurrency.toUpperCase(java.util.Locale.ROOT)
            + "/" + quoteCurrency.toUpperCase(java.util.Locale.ROOT);
    if (!currencyRepository.findByNameIgnoreCase(pairName).isEmpty()) {
        return "Currency pair already exists";
    }
    currency.setBaseCurrency(baseCurrency.toUpperCase(java.util.Locale.ROOT));
    currency.setQuoteCurrency(quoteCurrency.toUpperCase(java.util.Locale.ROOT));
    currency.setName(pairName);
    currency.setActive(true);
    currencyRepository.save(currency);
    return "Currency saved successfully";

}

// return all curencies
public List<Currency> getAll() {
    return currencyRepository.findAll();
}

public List<Currency> getActive() {
    return currencyRepository.findByActiveTrueOrderByNameAsc();
}

// return one currency, or an empty optional if the id is unknown
public Optional<Currency> getById(UUID id) {
    return  currencyRepository.findById(id);
}

// change the name of an existing currency
public String update(UUID id, Currency newData) {
    Optional<Currency> found = currencyRepository.findById(id);
    if (found.isEmpty()) {
        return "The currency with that id does not exist";
    }
    String baseCurrency = newData.getBaseCurrency() == null ? "" : newData.getBaseCurrency().trim();
    String quoteCurrency = newData.getQuoteCurrency() == null ? "" : newData.getQuoteCurrency().trim();
    if (!isValidCurrencyCode(baseCurrency) || !isValidCurrencyCode(quoteCurrency)) {
        return "Base and quote currency codes must be valid three-letter ISO 4217 codes";
    }
    String pairName = baseCurrency.toUpperCase(java.util.Locale.ROOT)
            + "/" + quoteCurrency.toUpperCase(java.util.Locale.ROOT);
    boolean duplicate = currencyRepository.findByNameIgnoreCase(pairName).stream()
            .anyMatch(existing -> !existing.getId().equals(id));
    if (duplicate) {
        return "Currency pair already exists";
    }
    Currency currency = found.get();
    currency.setName(pairName);
    currency.setBaseCurrency(baseCurrency.toUpperCase(java.util.Locale.ROOT));
    currency.setQuoteCurrency(quoteCurrency.toUpperCase(java.util.Locale.ROOT));
    currency.setActive(newData.isActive());
    currencyRepository.save(currency);
    return "Currency updated successfully";
}

private boolean isValidCurrencyCode(String code) {
    if (!code.matches("[A-Za-z]{3}")) {
        return false;
    }
    try {
        java.util.Currency.getInstance(code.toUpperCase(java.util.Locale.ROOT));
        return true;
    } catch (IllegalArgumentException exception) {
        return false;
    }
}

public String deactivate(UUID id) {
    Optional<Currency> found = currencyRepository.findById(id);
    if (found.isEmpty()) {
        return "The currency with that id does not exist";
    }
    Currency currency = found.get();
    currency.setActive(false);
    currencyRepository.save(currency);
    return "Currency deactivated successfully";
}


// delete a currency by id
public String delete(UUID id) {
    if (!currencyRepository.existsById(id)) {
        return "The currency with that id does not exist";
    }
    currencyRepository.deleteById(id);
    return "Currency deleted successfully";
}

    // C3: currencies nobody holds
    public List<Currency> getUnused() {
        return currencyRepository.findAll().stream()
                .filter(currency -> analystRepository.findByCurrencyId(currency.getId()).isEmpty())
                .toList();
    }
}