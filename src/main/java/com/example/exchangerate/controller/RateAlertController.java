package com.example.exchangerate.controller;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.exchangerate.entity.AlertStatus;
import com.example.exchangerate.entity.RateAlert;
import com.example.exchangerate.entity.Subscriber;
import com.example.exchangerate.service.AuthService;
import com.example.exchangerate.service.RateAlertService;

@RestController
@RequestMapping("/api/rate-alerts")
public class RateAlertController {

    @Autowired
    private RateAlertService rateAlertService;

    @Autowired
    private AuthService authService;

    @PostMapping("/save")
    public ResponseEntity<String> save(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody RateAlert rateAlert) {
        Optional<Subscriber> user = currentUser(authorization);
        if (user.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Sign in is required");
        }
        String message = rateAlertService.save(rateAlert, user.get());
        if (message.equals("Rate alert saved successfully")) {
            return ResponseEntity.status(HttpStatus.CREATED).body(message);
        }
        if (message.startsWith("An active alert") || message.startsWith("Analyst already")) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(message);
        }
        return ResponseEntity.badRequest().body(message);
    }

    @GetMapping("/all")
    public ResponseEntity<List<RateAlert>> getAll(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        Optional<Subscriber> user = currentUser(authorization);
        return user.map(subscriber -> ResponseEntity.ok(rateAlertService.getAll(subscriber.getId())))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getById(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable UUID id) {
        Optional<Subscriber> user = currentUser(authorization);
        if (user.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Sign in is required");
        }
        return rateAlertService.getById(id, user.get().getId())
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body("The rate alert does not exist"));
    }

    @PutMapping("/update/{id}")
    public ResponseEntity<String> update(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable UUID id,
            @RequestBody RateAlert rateAlert) {
        Optional<Subscriber> user = currentUser(authorization);
        if (user.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Sign in is required");
        }
        String message = rateAlertService.update(id, rateAlert, user.get().getId());
        if (message.equals("The rate alert with that id does not exist")) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(message);
        }
        if (message.startsWith("An active alert")) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(message);
        }
        if (!message.equals("Rate alert updated successfully")) {
            return ResponseEntity.badRequest().body(message);
        }
        return ResponseEntity.ok(message);
    }

    @DeleteMapping("/delete/{id}")
    public ResponseEntity<String> delete(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable UUID id) {
        Optional<Subscriber> user = currentUser(authorization);
        if (user.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Sign in is required");
        }
        String message = rateAlertService.delete(id, user.get().getId());
        if (message.equals("The rate alert with that id does not exist")) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(message);
        }
        return ResponseEntity.ok(message);
    }

    @GetMapping("/by-status")
    public ResponseEntity<?> getByStatus(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam AlertStatus status) {
        Optional<Subscriber> user = currentUser(authorization);
        if (user.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Sign in is required");
        }
        return ResponseEntity.ok(rateAlertService.getByStatus(status, user.get().getId()));
    }

    @GetMapping("/between")
    public ResponseEntity<?> getBetween(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam String start,
            @RequestParam String end) {
        Optional<Subscriber> user = currentUser(authorization);
        if (user.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Sign in is required");
        }
        return ResponseEntity.ok(rateAlertService.getBetween(
                LocalDate.parse(start), LocalDate.parse(end), user.get().getId()));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<String> updateStatus(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable UUID id,
            @RequestParam AlertStatus status) {
        Optional<Subscriber> user = currentUser(authorization);
        if (user.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Sign in is required");
        }
        String message = rateAlertService.updateStatus(id, status, user.get().getId());
        if (message.equals("The rate alert with that id does not exist")) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(message);
        }
        if (message.startsWith("Cannot change status")) {
            return ResponseEntity.badRequest().body(message);
        }
        return ResponseEntity.ok(message);
    }

    @GetMapping("/stats/by-status")
    public ResponseEntity<?> getStatsByStatus(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        Optional<Subscriber> user = currentUser(authorization);
        if (user.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Sign in is required");
        }
        return ResponseEntity.ok(rateAlertService.getStatsByStatus(user.get().getId()));
    }

    @GetMapping("/page")
    public ResponseEntity<?> getPage(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size,
            @RequestParam(defaultValue = "expiryDate,desc") String sort) {
        Optional<Subscriber> user = currentUser(authorization);
        if (user.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Sign in is required");
        }
        if (page < 0 || size < 1 || size > 100) {
            return ResponseEntity.badRequest().body("Page must be non-negative and size must be from 1 to 100");
        }

        String[] parts = sort.split(",", 2);
        Sort.Direction direction = parts.length > 1 && parts[1].equalsIgnoreCase("desc")
                ? Sort.Direction.DESC : Sort.Direction.ASC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, parts[0]));
        try {
            Page<RateAlert> result = rateAlertService.getPage(pageable, user.get().getId());
            return ResponseEntity.ok(result);
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(exception.getMessage());
        }
    }

    private Optional<Subscriber> currentUser(String authorization) {
        return authService.getSession(authorization);
    }
}
