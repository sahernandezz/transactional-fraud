package com.payflow.gateway.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionResponse(
        String transactionId,
        String userId,
        BigDecimal amount,
        String currency,
        String merchantName,
        String country,
        String status,
        LocalDateTime createdAt
) {}

