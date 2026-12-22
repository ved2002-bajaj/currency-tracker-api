package com.project.currency_tracker_api.controller;

import com.project.currency_tracker_api.dto.ConversionResponse;
import com.project.currency_tracker_api.entity.ConversionHistory;
import com.project.currency_tracker_api.service.CurrencyService;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Pattern;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/rates")
@Validated
public class CurrencyController {

    private final CurrencyService currencyService;

    public CurrencyController(CurrencyService currencyService) {
        this.currencyService = currencyService;
    }

    @GetMapping("/convert")
    public ConversionResponse convert(
            @RequestParam @Pattern(regexp = "^[A-Za-z]{3}$", message = "Currency code must be 3 letters") String from,
            @RequestParam @Pattern(regexp = "^[A-Za-z]{3}$", message = "Currency code must be 3 letters") String to,
            @RequestParam @DecimalMin(value = "0.01", message = "Amount must be greater than 0") BigDecimal amount
    ) {
        return currencyService.convert(from, to, amount);
    }

    @GetMapping("/history")
    public List<ConversionHistory> getHistory() {
        return currencyService.getHistory();
    }
}