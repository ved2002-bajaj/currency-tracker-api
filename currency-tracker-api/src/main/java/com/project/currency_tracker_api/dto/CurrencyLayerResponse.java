package com.project.currency_tracker_api.dto;

import java.math.BigDecimal;
import java.util.Map;

public record CurrencyLayerResponse(
        boolean success,
        long timestamp,
        String source,
        Map<String, BigDecimal> quotes
) {}
