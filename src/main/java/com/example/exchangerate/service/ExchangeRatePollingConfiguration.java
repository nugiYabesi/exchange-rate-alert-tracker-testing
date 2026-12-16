package com.example.exchangerate.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

@Configuration
public class ExchangeRatePollingConfiguration {
    @Bean
    RestTemplate exchangeRateRestTemplate(
            @Value("${app.rates.timeout-seconds:5}") long timeoutSeconds) {
        int timeoutMillis = (int) Math.min(Integer.MAX_VALUE, Math.max(1, timeoutSeconds) * 1000L);
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(timeoutMillis);
        requestFactory.setReadTimeout(timeoutMillis);
        return new RestTemplate(requestFactory);
    }
}
