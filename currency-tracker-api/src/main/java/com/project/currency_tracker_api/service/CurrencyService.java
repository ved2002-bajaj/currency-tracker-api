package com.project.currency_tracker_api.service;

import com.project.currency_tracker_api.dto.ConversionResponse;
import com.project.currency_tracker_api.dto.CurrencyLayerResponse;
import com.project.currency_tracker_api.entity.ConversionHistory;
import com.project.currency_tracker_api.repo.ConversionHistoryRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
public class CurrencyService {

    private static final Duration CACHE_TTL = Duration.ofHours(1);

    private final RestClient restClient;
    private final String apiKey;
    private final ConversionHistoryRepository historyRepository;

    // Simple in-memory cache so we don't hit Currencylayer on every request
    private volatile CurrencyLayerResponse cachedRates;
    private volatile Instant lastFetchedAt;

    public CurrencyService(
            RestClient restClient,
            @Value("${exchange.api.key}") String apiKey,
            ConversionHistoryRepository historyRepository
    ) {
        this.restClient = restClient;
        this.apiKey = apiKey;
        this.historyRepository = historyRepository;
    }

    public ConversionResponse convert(String from, String to, BigDecimal amount) {
        String source = from.trim().toUpperCase();
        String target = to.trim().toUpperCase();

        CurrencyLayerResponse apiResponse = getLiveRatesWithCache();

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

        // Save conversion to MySQL
        ConversionHistory record = new ConversionHistory(
                source,
                target,
                amount,
                exchangeRate,
                convertedAmount,
                Instant.now()
        );
        historyRepository.save(record);

        return new ConversionResponse(
                source,
                target,
                amount,
                exchangeRate,
                convertedAmount,
                apiResponse.timestamp()
        );
    }

    public List<ConversionHistory> getHistory() {
        return historyRepository.findAllByOrderByCreatedAtDesc();
    }

    private CurrencyLayerResponse getLiveRatesWithCache() {
        Instant now = Instant.now();
        if (cachedRates != null && lastFetchedAt != null
                && Duration.between(lastFetchedAt, now).compareTo(CACHE_TTL) < 0) {
            return cachedRates;
        }

        synchronized (this) {
            // Double-check inside synchronized block to avoid duplicate API calls
            now = Instant.now();
            if (cachedRates != null && lastFetchedAt != null
                    && Duration.between(lastFetchedAt, now).compareTo(CACHE_TTL) < 0) {
                return cachedRates;
            }

            CurrencyLayerResponse freshResponse;
            try {
                freshResponse = restClient.get()
                        .uri(uriBuilder -> uriBuilder
                                .path("/live")
                                .queryParam("access_key", apiKey)
                                .build())
                        .retrieve()
                        .body(CurrencyLayerResponse.class);
            } catch (RestClientException ex) {
                throw new RuntimeException("Failed to reach Currencylayer API: " + ex.getMessage(), ex);
            }

            if (freshResponse == null || !freshResponse.success() || freshResponse.quotes() == null) {
                throw new IllegalStateException("Invalid response received from Currencylayer API");
            }

            this.cachedRates = freshResponse;
            this.lastFetchedAt = now;
            return freshResponse;
        }
    }
}