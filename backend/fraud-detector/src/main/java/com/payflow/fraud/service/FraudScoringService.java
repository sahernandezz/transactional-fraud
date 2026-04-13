package com.payflow.fraud.service;

import com.payflow.common.event.RiskLevel;
import com.payflow.common.event.TransactionEvent;
import com.payflow.fraud.dto.FraudResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

@Service
public class FraudScoringService {

    private static final Logger log = LoggerFactory.getLogger(FraudScoringService.class);

    private static final int VELOCITY_THRESHOLD = 5;           // >5 tx/min = suspicious
    private static final BigDecimal HIGH_AMOUNT = new BigDecimal("1000");
    private static final Duration GEO_WINDOW = Duration.ofHours(1);
    private static final Duration VELOCITY_WINDOW = Duration.ofMinutes(1);

    // In-memory sliding windows (per user)
    private final Map<String, Deque<LocalDateTime>> velocityMap = new ConcurrentHashMap<>();
    private final Map<String, CountryTimestamp> lastLocationMap = new ConcurrentHashMap<>();

    public FraudResult evaluate(TransactionEvent event) {
        int score = 0;
        List<String> rules = new ArrayList<>();

        // ── Rule 1: Velocity — >5 tx/minute ────────────────────
        score += checkVelocity(event, rules);

        // ── Rule 2: High amount — >$1,000 ──────────────────────
        score += checkHighAmount(event, rules);

        // ── Rule 3: Geo anomaly — different country in <1h ─────
        score += checkGeoAnomaly(event, rules);

        // ── Rule 4: Suspicious merchant categories ─────────────
        score += checkMerchantCategory(event, rules);

        RiskLevel level = determineRiskLevel(score);

        if (!rules.isEmpty()) {
            log.warn("🚨 Fraud scoring for tx {}: score={}, level={}, rules={}",
                    event.transactionId(), score, level, rules);
        }

        return new FraudResult(score, level, rules);
    }

    // ────────────────────────────────────────────────────────────
    // Rule implementations
    // ────────────────────────────────────────────────────────────

    private int checkVelocity(TransactionEvent event, List<String> rules) {
        Deque<LocalDateTime> timestamps = velocityMap
                .computeIfAbsent(event.userId(), k -> new ConcurrentLinkedDeque<>());

        LocalDateTime now = event.timestamp();
        LocalDateTime windowStart = now.minus(VELOCITY_WINDOW);

        // Prune old entries
        while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(windowStart)) {
            timestamps.pollFirst();
        }

        timestamps.addLast(now);

        if (timestamps.size() > VELOCITY_THRESHOLD) {
            rules.add("VELOCITY: " + timestamps.size() + " tx in last minute (threshold: " + VELOCITY_THRESHOLD + ")");
            return 35;
        }
        return 0;
    }

    private int checkHighAmount(TransactionEvent event, List<String> rules) {
        if (event.amount().compareTo(HIGH_AMOUNT) > 0) {
            rules.add("HIGH_AMOUNT: $" + event.amount() + " exceeds $" + HIGH_AMOUNT + " threshold");
            return 30;
        }
        return 0;
    }

    private int checkGeoAnomaly(TransactionEvent event, List<String> rules) {
        String userId = event.userId();
        String currentCountry = event.country();

        if (currentCountry == null || currentCountry.isBlank()) return 0;

        CountryTimestamp previous = lastLocationMap.get(userId);
        lastLocationMap.put(userId, new CountryTimestamp(currentCountry, event.timestamp()));

        if (previous != null
                && !previous.country().equalsIgnoreCase(currentCountry)
                && Duration.between(previous.timestamp(), event.timestamp()).compareTo(GEO_WINDOW) < 0) {

            rules.add("GEO_ANOMALY: Country changed from " + previous.country()
                    + " to " + currentCountry + " in <1h");
            return 40;
        }
        return 0;
    }

    private int checkMerchantCategory(TransactionEvent event, List<String> rules) {
        if (event.merchantCategory() == null) return 0;

        Set<String> suspicious = Set.of("gambling", "crypto", "adult", "money_transfer");
        if (suspicious.contains(event.merchantCategory().toLowerCase())) {
            rules.add("SUSPICIOUS_CATEGORY: " + event.merchantCategory());
            return 20;
        }
        return 0;
    }

    // ────────────────────────────────────────────────────────────

    private RiskLevel determineRiskLevel(int score) {
        if (score >= 70) return RiskLevel.CRITICAL;
        if (score >= 50) return RiskLevel.HIGH;
        if (score >= 30) return RiskLevel.MEDIUM;
        return RiskLevel.LOW;
    }

    private record CountryTimestamp(String country, LocalDateTime timestamp) {}
}

