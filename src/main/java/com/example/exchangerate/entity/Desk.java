package com.example.exchangerate.entity;

import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "desks")
public  class Desk {

    @Id
    private UUID id = UUID.randomUUID();

    private int deskNumber;

    private String name;

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
         this.id = id;
    }

    public  int getDeskNumber () {
        return deskNumber;
    }

    public void setDeskNumber(int deskNumber) {
        this.deskNumber = deskNumber;
    }

    public String getName() {
        return name;
    }

    public void setName(String name){
        this.name = name;
    }
}