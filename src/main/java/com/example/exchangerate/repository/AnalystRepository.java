package com.example.exchangerate.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import com.example.exchangerate.entity.Analyst;

public interface AnalystRepository extends MongoRepository<Analyst, UUID> {

    @Query("{ 'currencies.$id': ?0 }")
    List<Analyst> findByCurrencyId(UUID currencyId);

    @Query(value = "{ 'desk.$id': ?0 }", exists = true)
    boolean existsByDeskId(UUID deskId);
}