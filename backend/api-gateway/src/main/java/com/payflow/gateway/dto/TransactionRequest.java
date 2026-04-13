package com.payflow.gateway.dto;

import java.math.BigDecimal;

public record TransactionRequest(
        String userId,
        BigDecimal amount,
        String currency,
        String merchantName,
        String merchantCategory,
        String country,
        double latitude,
        double longitude,
        String cardLast4
) {}

