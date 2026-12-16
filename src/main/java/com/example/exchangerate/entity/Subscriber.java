package com.example.exchangerate.entity;

import  java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnore;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "subscribers")
public  class Subscriber {

    @Id
    private UUID id = UUID.randomUUID();

    private String firstName;
    private String lastName;

    @Indexed(unique = true)
    private String subscriberCode;

    private String email;

    private String country;

    @JsonIgnore
    private String passwordHash;

    private String notificationEmail;

    private String phoneNumber;

    private String role = "USER";

    public UUID getId() {
        return id;
    }

    public void setId(UUID id){
        this.id = id;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName){
        this.firstName= firstName;
    }

    public String getlastName() {
        return lastName;
    }

    public void setLastName(String lastName){
        this.lastName= lastName;
    }


    public String getSubscriberCode() {
        return subscriberCode;
    }

    public void setSubscriberCode(String subscriberCode){
        this.subscriberCode= subscriberCode;
    }


    public String getEmail() {
        return email;
    }

    public void setEmail(String email){
        this.email= email;
    }


    public String getCountry() {
        return country;
    }

    public void setCountry(String country){
        this.country= country;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getNotificationEmail() {
        return notificationEmail;
    }

    public void setNotificationEmail(String notificationEmail) {
        this.notificationEmail = notificationEmail;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

}