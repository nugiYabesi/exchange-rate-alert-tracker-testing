package com.example.exchangerate.repository;

import java.util.UUID;

import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;


import com.example.exchangerate.entity.Desk;

public interface DeskRepository extends MongoRepository<Desk, UUID> {

    Optional<Desk> findByDeskNumber(int deskNumber);

    java.util.List<Desk> findAllByOrderByDeskNumberAsc();
}