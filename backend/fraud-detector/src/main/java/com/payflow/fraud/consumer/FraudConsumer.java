package com.payflow.fraud.consumer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.payflow.common.entity.FraudAlert;
import com.payflow.common.event.FraudAlertEvent;
import com.payflow.common.event.RiskLevel;
import com.payflow.common.event.TransactionEvent;
import com.payflow.common.repository.FraudAlertRepository;
import com.payflow.fraud.dto.FraudResult;
import com.payflow.fraud.service.FraudScoringService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.UUID;

@Component
public class FraudConsumer {

    private static final Logger log = LoggerFactory.getLogger(FraudConsumer.class);
    private static final String FRAUD_ALERTS_TOPIC = "fraud-alerts";

    private final FraudScoringService scoringService;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final FraudAlertRepository fraudAlertRepository;
    private final ObjectMapper objectMapper;

    public FraudConsumer(FraudScoringService scoringService,
                         KafkaTemplate<String, Object> kafkaTemplate,
                         FraudAlertRepository fraudAlertRepository,
                         ObjectMapper objectMapper) {
        this.scoringService = scoringService;
        this.kafkaTemplate = kafkaTemplate;
        this.fraudAlertRepository = fraudAlertRepository;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(
            topics = "transactions",
            groupId = "fraud-detector",
            properties = {
                    "spring.json.value.default.type=com.payflow.common.event.TransactionEvent"
            }
    )
    public void consume(TransactionEvent event) {
        log.debug("Evaluating transaction {} for fraud", event.transactionId());

        FraudResult result = scoringService.evaluate(event);

        if (result.riskLevel() == RiskLevel.LOW) {
            log.debug("Transaction {} — LOW risk (score {}), no alert", event.transactionId(), result.score());
            return;
        }

        // ── Fraud detected → persist + publish alert ───────────
        String alertId = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now();

        // Persist to PostgreSQL
        FraudAlert entity = new FraudAlert();
        entity.setId(alertId);
        entity.setTransactionId(event.transactionId());
        entity.setUserId(event.userId());
        entity.setRiskLevel(result.riskLevel());
        entity.setRiskScore(result.score());
        entity.setTransactionAmount(event.amount());
        entity.setCountry(event.country());
        entity.setDetectedAt(now);
        try {
            entity.setTriggeredRules(objectMapper.writeValueAsString(result.triggeredRules()));
        } catch (JsonProcessingException e) {
            entity.setTriggeredRules(result.triggeredRules().toString());
        }

        fraudAlertRepository.save(entity);

        // Publish to Kafka for real-time notification
        FraudAlertEvent alertEvent = new FraudAlertEvent(
                alertId,
                event.transactionId(),
                event.userId(),
                result.riskLevel(),
                result.score(),
                result.triggeredRules(),
                event.amount(),
                event.country(),
                now
        );

        kafkaTemplate.send(FRAUD_ALERTS_TOPIC, event.transactionId(), alertEvent);

        log.warn("🚨 FRAUD ALERT [{}] tx={} user={} score={} rules={}",
                result.riskLevel(), event.transactionId(), event.userId(),
                result.score(), result.triggeredRules());
    }
}

