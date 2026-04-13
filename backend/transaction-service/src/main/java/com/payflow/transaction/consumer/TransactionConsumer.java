package com.payflow.transaction.consumer;

import com.payflow.common.entity.Transaction;
import com.payflow.common.entity.TransactionStatus;
import com.payflow.common.event.TransactionEvent;
import com.payflow.common.repository.TransactionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class TransactionConsumer {

    private static final Logger log = LoggerFactory.getLogger(TransactionConsumer.class);

    private final TransactionRepository transactionRepository;

    public TransactionConsumer(TransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    @KafkaListener(
            topics = "transactions",
            groupId = "transaction-service",
            properties = {
                    "spring.json.value.default.type=com.payflow.common.event.TransactionEvent"
            }
    )
    public void consume(TransactionEvent event) {
        log.info("Consuming transaction {} for user {} — ${} {}",
                event.transactionId(), event.userId(), event.amount(), event.currency());

        Transaction tx = new Transaction();
        tx.setId(event.transactionId());
        tx.setUserId(event.userId());
        tx.setAmount(event.amount());
        tx.setCurrency(event.currency());
        tx.setMerchantName(event.merchantName());
        tx.setMerchantCategory(event.merchantCategory());
        tx.setCountry(event.country());
        tx.setLatitude(event.latitude());
        tx.setLongitude(event.longitude());
        tx.setCardLast4(event.cardLast4());
        tx.setStatus(TransactionStatus.APPROVED);
        tx.setCreatedAt(event.timestamp());
        tx.setProcessedAt(LocalDateTime.now());

        transactionRepository.save(tx);

        log.info("Transaction {} persisted with status {}", tx.getId(), tx.getStatus());
    }
}

