package com.example.exchangerate.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.mongodb.repository.MongoRepository;

import com.example.exchangerate.entity.Subscriber;

public interface SubscriberRepository extends MongoRepository<Subscriber, UUID> {

    List<Subscriber> findByCountryIgnoreCaseOrderByLastNameAsc(String country);

    java.util.Optional<Subscriber> findByEmailIgnoreCase(String email);
}