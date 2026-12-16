package com.example.exchangerate.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.DBRef;

@Document(collection = "analysts")
public class Analyst {

    @Id
    private UUID id = UUID.randomUUID();

    private String firstName;

    private String lastName;
    
    private String email;

    @DBRef
    private Desk desk;

    @DBRef
    private List<Currency> currencies = new ArrayList<>();

public UUID getId() {
    return id;
}

public void setId(UUID id) {
    this.id = id;
}
    
public String  getFirstName() {
    return firstName;
}

public void setFirstName(String firstName) {
    this.firstName = firstName;
}

public String  getLastName() {
    return lastName;
}

public void setLastName(String lastName) {
    this.lastName = lastName;
}

public String  getEmail() {
    return email;
}

public void setEmail(String email) {
    this.email = email;
}

public Desk  getDesk() {
    return desk;
}

public void setDesk(Desk desk) {
    this.desk = desk;
}

public List<Currency> getCurrencies() {
    return currencies;
}

public void setCurrencies(List<Currency>  currencies) {
    this.currencies = currencies;
}

}