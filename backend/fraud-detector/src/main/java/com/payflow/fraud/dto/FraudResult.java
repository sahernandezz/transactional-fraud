package com.payflow.fraud.dto;

import com.payflow.common.event.RiskLevel;

import java.util.List;

public record FraudResult(
        int score,
        RiskLevel riskLevel,
        List<String> triggeredRules
) {}

