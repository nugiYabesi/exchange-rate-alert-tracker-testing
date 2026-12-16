package com.example.exchangerate.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import com.example.exchangerate.entity.AlertStatus;
import com.example.exchangerate.entity.RateAlert;

public interface RateAlertRepository extends MongoRepository<RateAlert, UUID> {

    @Query("{ 'subscriber.$id': ?0 }")
    List<RateAlert> findBySubscriberId(UUID subscriberId);

    @Query("{ '_id': ?0, 'subscriber.$id': ?1 }")
    java.util.Optional<RateAlert> findOwnedById(UUID alertId, UUID subscriberId);

    @Query(value = "{ 'subscriber.$id': ?0, 'currencyPair': ?1, 'targetRate': ?2, "
            + "'direction': ?3, 'status': 'ACTIVE' }", exists = true)
    boolean existsActiveDuplicate(UUID subscriberId, String currencyPair, double targetRate, String direction);

    @Query(value = "{ 'subscriber.$id': ?0, 'currencyPair': ?1, 'targetRate': ?2, "
            + "'direction': ?3, 'status': 'ACTIVE', '_id': { '$ne': ?4 } }", exists = true)
    boolean existsOtherActiveDuplicate(
            UUID subscriberId, String currencyPair, double targetRate, String direction, UUID excludedAlertId);

    List<RateAlert> findByStatusOrderByExpiryDateAsc(AlertStatus status);

    List<RateAlert> findByStatus(AlertStatus status);

    List<RateAlert> findByExpiryDateBetweenOrderByExpiryDateAsc(LocalDate start, LocalDate end);

    @Query(value = "{ 'analyst.$id': ?0, 'expiryDate': ?1, 'status': { $ne: ?2 } }", exists = true)
    boolean existsByAnalystAndExpiryDateAndStatusNot(UUID analystId, LocalDate expiryDate, AlertStatus status);

    @Query("{ 'analyst.$id': ?0 }")
    List<RateAlert> findByAnalystId(UUID analystId);

    long countByExpiryDate(LocalDate expiryDate);

    long countByStatus(AlertStatus status);
}
