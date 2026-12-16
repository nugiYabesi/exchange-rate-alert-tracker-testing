package com.example.exchangerate.controller;

import java.util.List;
import java.util.Locale;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.exchangerate.entity.ExchangeRate;
import com.example.exchangerate.service.AuthService;
import com.example.exchangerate.service.CurrencyService;
import com.example.exchangerate.service.ExchangeRateService;

@RestController
@RequestMapping("/api/rates")
public class ExchangeRateController {
    private final ExchangeRateService exchangeRateService;
    private final AuthService authService;
    private final CurrencyService currencyService;

    public ExchangeRateController(ExchangeRateService exchangeRateService, AuthService authService,
            CurrencyService currencyService) {
        this.exchangeRateService = exchangeRateService;
        this.authService = authService;
        this.currencyService = currencyService;
    }

    @GetMapping("/{base}/{quote}/latest")
    public ResponseEntity<?> latest(@RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable String base, @PathVariable String quote) {
        if (authService.getSession(authorization).isEmpty()) return ResponseEntity.status(401).body("Sign in is required");
        String pair = pair(base, quote);
        if (!currencyService.getActive().stream().anyMatch(currency -> pair.equalsIgnoreCase(currency.getName()))) {
            return ResponseEntity.notFound().build();
        }
        return exchangeRateService.latest(base, quote).<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/{base}/{quote}/history")
    public ResponseEntity<?> history(@RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable String base, @PathVariable String quote) {
        if (authService.getSession(authorization).isEmpty()) return ResponseEntity.status(401).body("Sign in is required");
        String pair = pair(base, quote);
        if (!currencyService.getActive().stream().anyMatch(currency -> pair.equalsIgnoreCase(currency.getName()))) {
            return ResponseEntity.notFound().build();
        }
        List<ExchangeRate> history = exchangeRateService.history(base, quote);
        return ResponseEntity.ok(history);
    }

    private String pair(String base, String quote) {
        return base.toUpperCase(Locale.ROOT) + "/" + quote.toUpperCase(Locale.ROOT);
    }
}
