package com.example.exchangerate.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.mongodb.repository.MongoRepository;

import com.example.exchangerate.entity.Currency;

public interface CurrencyRepository extends MongoRepository<Currency, UUID> {

    List<Currency> findByNameIgnoreCase(String name);

    List<Currency> findByActiveTrueOrderByNameAsc();
}