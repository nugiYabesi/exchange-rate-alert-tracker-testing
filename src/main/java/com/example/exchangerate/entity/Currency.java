package com.example.exchangerate.entity;

import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnore;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "currencies")
public class Currency {

    @Id
    private UUID id = UUID.randomUUID();

    private String name;

    private String baseCurrency;

    private String quoteCurrency;

    private boolean active = true;

    @JsonIgnore
    @Transient
    private List<Analyst> analysts;

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }
    
     public void setName(String name) {
        this.name = name;
    }

     public String getBaseCurrency() {
         return baseCurrency;
     }

     public void setBaseCurrency(String baseCurrency) {
         this.baseCurrency = baseCurrency;
     }

     public String getQuoteCurrency() {
         return quoteCurrency;
     }

     public void setQuoteCurrency(String quoteCurrency) {
         this.quoteCurrency = quoteCurrency;
     }

     public boolean isActive() {
         return active;
     }

     public void setActive(boolean active) {
         this.active = active;
     }

    public List<Analyst> getAnalysts() {
        return analysts;

    }

    public void setAnalysts(List<Analyst> analysts) {
        this.analysts = analysts;
    }

}