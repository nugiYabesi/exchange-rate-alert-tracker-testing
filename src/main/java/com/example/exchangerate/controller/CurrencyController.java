package com.example.exchangerate.controller;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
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
import org.springframework.web.bind.annotation.RestController;

import com.example.exchangerate.entity.Currency;
import com.example.exchangerate.entity.Subscriber;
import com.example.exchangerate.service.AuthService;
import com.example.exchangerate.service.CurrencyService;

@RestController
@RequestMapping("/api/currencies")
public class CurrencyController {

  @Autowired 
  private CurrencyService currencyService; 

  @Autowired
  private AuthService authService;

// POST /api/currencies/save
  @PostMapping("/save")
  public ResponseEntity<String> save(
          @RequestHeader(value = "Authorization", required = false) String authorization,
          @RequestBody Currency currency) {
    if (!isAdmin(authorization)) {
      return accessDenied(authorization);
    }
    String message = currencyService.save(currency);
    if (message.startsWith("Base") || message.startsWith("Currency pair already")) {
      return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(message);
    }
    return ResponseEntity.status(HttpStatus.CREATED).body(message);
    }

    // GET /api/currencies/all
    @GetMapping("/all")
    public ResponseEntity<List<Currency>> getAll() {
        return ResponseEntity.status(HttpStatus.OK).body(currencyService.getAll());
    }

    // GET /api/currencies/active
    @GetMapping("/active")
    public ResponseEntity<List<Currency>> getActive(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        if (authService.getSession(authorization).isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(currencyService.getActive());
    }

    // GET /api/currencies/{id}
    @GetMapping("/{id}")
    public ResponseEntity<?> getById(@PathVariable UUID id) {
        Optional<Currency> found = currencyService.getById(id);
        if (found.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("The currency with that id does not exist");
        } else {
            return ResponseEntity.status(HttpStatus.OK).body(found.get());
        }
    }

    // PUT /api/currencies/update/{id}
    @PutMapping("/update/{id}")
    public ResponseEntity<String> update(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable UUID id,
            @RequestBody Currency currency) {
        if (!isAdmin(authorization)) {
            return accessDenied(authorization);
        }
        String message = currencyService.update(id, currency);
        if (message.equals("The currency with that id does not exist")) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(message);
        } else if (message.startsWith("Base") || message.startsWith("Currency pair already")) {
            return ResponseEntity.badRequest().body(message);
        } else {
            return ResponseEntity.status(HttpStatus.OK).body(message);
        }
    }

    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<String> deactivate(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable UUID id) {
        if (!isAdmin(authorization)) {
            return accessDenied(authorization);
        }
        String message = currencyService.deactivate(id);
        if (message.equals("The currency with that id does not exist")) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(message);
        }
        return ResponseEntity.ok(message);
    }

    // DELETE /api/currencies/delete/{id}
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<String> delete(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable UUID id) {
        if (!isAdmin(authorization)) {
            return accessDenied(authorization);
        }
        String message = currencyService.delete(id);
        if (message.equals("The currency with that id does not exist")) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(message);
        } else {
            return ResponseEntity.status(HttpStatus.OK).body(message);
        }
    }

        // GET /api/currencies/unused
    @GetMapping("/unused")
    public ResponseEntity<List<Currency>> getUnused() {
        return ResponseEntity.status(HttpStatus.OK).body(currencyService.getUnused());
    }

    private boolean isAdmin(String authorization) {
        return authService.getSession(authorization)
                .map(Subscriber::getRole)
                .filter("ADMIN"::equalsIgnoreCase)
                .isPresent();
    }

    private ResponseEntity<String> accessDenied(String authorization) {
        if (authService.getSession(authorization).isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Sign in is required");
        }
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Admin access is required");
    }
}

  