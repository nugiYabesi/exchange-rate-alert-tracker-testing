package com.example.exchangerate.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import com.example.exchangerate.entity.ExchangeRate;

public interface ExchangeRateRepository extends MongoRepository<ExchangeRate, UUID> {
    List<ExchangeRate> findByBaseCurrencyAndQuoteCurrencyOrderByTimestampDesc(
            String baseCurrency, String quoteCurrency, Pageable pageable);
    Optional<ExchangeRate> findFirstByBaseCurrencyAndQuoteCurrencyOrderByTimestampDesc(
            String baseCurrency, String quoteCurrency);
}
