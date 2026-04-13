package com.payflow.common.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record FraudAlertEvent(
        String alertId,
        String transactionId,
        String userId,
        RiskLevel riskLevel,
        int riskScore,
        List<String> triggeredRules,
        BigDecimal transactionAmount,
        String country,
        LocalDateTime detectedAt
) {}

