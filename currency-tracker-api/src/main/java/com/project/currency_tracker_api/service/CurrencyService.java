package com.project.currency_tracker_api.service;

import com.project.currency_tracker_api.dto.ConversionResponse;
import com.project.currency_tracker_api.dto.CurrencyLayerResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Map;

@Service
public class CurrencyService {

    private final RestClient restClient;
    private final String apiKey;

    public CurrencyService(
            RestClient restClient,
            @Value("${exchange.api.key}") String apiKey
    ) {
        this.restClient = restClient;
        this.apiKey = apiKey;
    }

    public ConversionResponse convert(String from, String to, BigDecimal amount) {
        String source = from.trim().toUpperCase();
        String target = to.trim().toUpperCase();

        CurrencyLayerResponse apiResponse;
        try {
            apiResponse = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/live")
                            .queryParam("access_key", apiKey)
                            .build())
                    .retrieve()
                    .body(CurrencyLayerResponse.class);
        } catch (RestClientException ex) {
            throw new RuntimeException("Failed to reach Currencylayer API: " + ex.getMessage(), ex);
        }

        if (apiResponse == null || !apiResponse.success() || apiResponse.quotes() == null) {
            throw new IllegalStateException("Invalid response received from Currencylayer API");
        }

        Map<String, BigDecimal> quotes = apiResponse.quotes();
        BigDecimal fromRate = source.equals(apiResponse.source())
                ? BigDecimal.ONE
                : quotes.get(apiResponse.source() + source);
        BigDecimal toRate = target.equals(apiResponse.source())
                ? BigDecimal.ONE
                : quotes.get(apiResponse.source() + target);

        if (fromRate == null) {
            throw new IllegalArgumentException("Unsupported source currency: " + source);
        }
        if (toRate == null) {
            throw new IllegalArgumentException("Unsupported target currency: " + target);
        }

        BigDecimal exchangeRate = toRate.divide(fromRate, MathContext.DECIMAL128)
                .setScale(6, RoundingMode.HALF_UP);
        BigDecimal convertedAmount = amount.multiply(exchangeRate)
                .setScale(2, RoundingMode.HALF_UP);

        return new ConversionResponse(
                source,
                target,
                amount,
                exchangeRate,
                convertedAmount,
                apiResponse.timestamp()
        );
    }
}