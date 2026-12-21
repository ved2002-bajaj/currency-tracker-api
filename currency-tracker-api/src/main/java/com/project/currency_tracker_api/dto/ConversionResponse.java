package com.project.currency_tracker_api.dto;

import java.math.BigDecimal;

public record ConversionResponse(

        String from,
        String to,
        BigDecimal originalAmount,
        BigDecimal exchangeRate,
        BigDecimal convertedAmount,
        long timestamp
) {
}
