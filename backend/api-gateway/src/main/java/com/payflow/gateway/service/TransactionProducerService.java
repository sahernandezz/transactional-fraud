package com.payflow.gateway.service;

import com.payflow.common.event.TransactionEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

@Service
public class TransactionProducerService {

    private static final Logger log = LoggerFactory.getLogger(TransactionProducerService.class);
    private static final String TOPIC = "transactions";

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public TransactionProducerService(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void send(TransactionEvent event) {
        // Key = userId → ensures partition affinity per user (important for fraud velocity checks)
        CompletableFuture<SendResult<String, Object>> future =
                kafkaTemplate.send(TOPIC, event.userId(), event);

        future.whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Failed to send transaction {} to Kafka: {}", event.transactionId(), ex.getMessage());
            } else {
                log.info("Transaction {} sent to partition {} offset {}",
                        event.transactionId(),
                        result.getRecordMetadata().partition(),
                        result.getRecordMetadata().offset());
            }
        });
    }
}

