package com.payflow.common.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionEvent(
        String transactionId,
        String userId,
        BigDecimal amount,
        String currency,
        String merchantName,
        String merchantCategory,
        String country,
        double latitude,
        double longitude,
        String cardLast4,
        LocalDateTime timestamp
) {}

