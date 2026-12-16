package com.example.exchangerate.controller;

import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.exchangerate.entity.Subscriber;
import com.example.exchangerate.service.AuthService;
import com.example.exchangerate.service.DashboardService;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    @Autowired
    private DashboardService dashboardService;

    @Autowired
    private AuthService authService;

    // GET /api/dashboard/summary
    @GetMapping("/summary")
    public ResponseEntity<?> getSummary(
            @org.springframework.web.bind.annotation.RequestHeader(value = "Authorization", required = false)
                    String authorization) {
        java.util.Optional<Subscriber> subscriber = authService.getSession(authorization);
        if (subscriber.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Sign in is required");
        }
        return ResponseEntity.status(HttpStatus.OK).body(dashboardService.getSummary(subscriber.get()));
    }
}
