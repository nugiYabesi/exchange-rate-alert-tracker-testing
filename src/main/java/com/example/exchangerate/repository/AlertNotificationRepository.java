package com.example.exchangerate.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import com.example.exchangerate.entity.AlertNotification;

public interface AlertNotificationRepository extends MongoRepository<AlertNotification, UUID> {

    List<AlertNotification> findBySubscriberCodeOrderBySentDateDesc(String subscriberCode);

    List<AlertNotification> findBySubscriberCodeOrderByTimestampDesc(String subscriberCode);

    List<AlertNotification> findByStatusIn(List<String> statuses);

    long countBySubscriberCode(String subscriberCode);

    @Query(value = "{ 'rateAlert.$id': ?0 }", exists = true)
    boolean existsByRateAlertId(UUID rateAlertId);

    @Query("{ 'rateAlert.$id': ?0 }")
    List<AlertNotification> findByRateAlertId(UUID rateAlertId);
}
